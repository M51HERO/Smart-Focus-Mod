using System.Collections.ObjectModel;
using System.ComponentModel;
using System.Runtime.CompilerServices;
using SmartFocusMode.Core.Models;
using SmartFocusMode.Core.Services;

namespace SmartFocusMode.Windows.ViewModels;

public sealed class MainViewModel : INotifyPropertyChanged
{
    private readonly TaskService _service;
    private TaskListRow? _selectedTask;

    public MainViewModel(TaskService service)
    {
        _service = service;
        Refresh();
    }

    public ObservableCollection<TaskListRow> Tasks { get; } = [];
    public ObservableCollection<CategoryFilterOption> CategoryFilters { get; } = [];
    public TaskListRow? SelectedTask
    {
        get => _selectedTask;
        set { _selectedTask = value; OnPropertyChanged(); }
    }

    public string TotalTasks { get; private set; } = "0";
    public string CompletedTasks { get; private set; } = "0";
    public string RequiredRemaining { get; private set; } = "0";
    public string HighPriorityOpen { get; private set; } = "0";
    public string StatusMessage { get; set; } = "جاهز";

    public event PropertyChangedEventHandler? PropertyChanged;

    public void Refresh(
        string? search = null,
        int priorityIndex = 0,
        int requirementIndex = 0,
        int statusIndex = 0,
        Guid? categoryId = null)
    {
        var filter = new TaskFilter(
            SearchText: search,
            CategoryId: categoryId,
            Priority: priorityIndex == 0 ? null : (TaskPriority)(priorityIndex - 1),
            IsRequired: requirementIndex switch { 1 => true, 2 => false, _ => null },
            IsCompleted: statusIndex switch { 1 => false, 2 => true, _ => null });

        var all = _service.GetTasks();
        var categories = _service.GetCategories().ToDictionary(x => x.Id, x => x.Name);
        var filteredIds = _service.GetTasks(filter).Select(x => x.Id).ToHashSet();
        Tasks.Clear();

        foreach (var parent in all.Where(x => x.ParentId is null))
        {
            if (filteredIds.Contains(parent.Id)) Tasks.Add(ToRow(parent, categories, false));
            foreach (var child in all.Where(x => x.ParentId == parent.Id))
                if (filteredIds.Contains(child.Id)) Tasks.Add(ToRow(child, categories, true));
        }

        foreach (var orphan in all.Where(x => x.ParentId.HasValue && all.All(p => p.Id != x.ParentId.Value)))
            if (filteredIds.Contains(orphan.Id)) Tasks.Add(ToRow(orphan, categories, true));

        CategoryFilters.Clear();
        CategoryFilters.Add(new CategoryFilterOption(null, "كل التصنيفات"));
        foreach (var category in _service.GetCategories())
            CategoryFilters.Add(new CategoryFilterOption(category.Id, category.Name));

        var summary = _service.GetDashboard();
        TotalTasks = summary.TotalTasks.ToString();
        CompletedTasks = summary.CompletedTasks.ToString();
        RequiredRemaining = summary.RequiredRemaining.ToString();
        HighPriorityOpen = summary.HighPriorityOpen.ToString();
        OnPropertyChanged(nameof(TotalTasks));
        OnPropertyChanged(nameof(CompletedTasks));
        OnPropertyChanged(nameof(RequiredRemaining));
        OnPropertyChanged(nameof(HighPriorityOpen));
    }

    public void SetStatus(string message)
    {
        StatusMessage = message;
        OnPropertyChanged(nameof(StatusMessage));
    }

    private static TaskListRow ToRow(TaskItem task, IReadOnlyDictionary<Guid, string> categories, bool child) =>
        new(task,
            child ? "↳  " + task.Title : task.Title,
            task.CategoryId.HasValue && categories.TryGetValue(task.CategoryId.Value, out var name) ? name : "—",
            task.Priority switch
            {
                TaskPriority.Low => "منخفضة",
                TaskPriority.Normal => "عادية",
                TaskPriority.High => "عالية",
                TaskPriority.Urgent => "عاجلة",
                _ => "—"
            },
            task.IsRequired ? "مطلوبة" : "اختيارية",
            task.IsCompleted ? "مكتملة" : "مفتوحة",
            task.UpdatedAt.ToLocalTime().ToString("yyyy/MM/dd HH:mm"));

    private void OnPropertyChanged([CallerMemberName] string? propertyName = null) =>
        PropertyChanged?.Invoke(this, new PropertyChangedEventArgs(propertyName));
}
