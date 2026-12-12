using System.Windows;
using SmartFocusMode.Core.Models;
using SmartFocusMode.Core.Services;

namespace SmartFocusMode.Windows.Views;

public sealed record FloatingTaskRow(string Title, string Priority);

public partial class FloatingTasksWindow : Window
{
    private readonly TaskService _service;

    public FloatingTasksWindow(TaskService service)
    {
        InitializeComponent();
        _service = service;
        RefreshTasks();
    }

    private void Refresh_Click(object sender, RoutedEventArgs e) => RefreshTasks();

    private void RefreshTasks()
    {
        var tasks = _service.GetTasks(new TaskFilter(IsRequired: true, IsCompleted: false));
        TasksGrid.ItemsSource = tasks.Select(x => new FloatingTaskRow(
            x.ParentId.HasValue ? "↳ " + x.Title : x.Title,
            x.Priority switch
            {
                TaskPriority.Low => "منخفضة",
                TaskPriority.Normal => "عادية",
                TaskPriority.High => "عالية",
                TaskPriority.Urgent => "عاجلة",
                _ => "—"
            })).ToArray();
    }
}
