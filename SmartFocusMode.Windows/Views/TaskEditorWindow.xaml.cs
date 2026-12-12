using System.Windows;
using SmartFocusMode.Core.Models;
using SmartFocusMode.Core.Services;

namespace SmartFocusMode.Windows.Views;

public sealed record TaskEditResult(
    string Title,
    Guid? ParentId,
    Guid? CategoryId,
    TaskPriority Priority,
    bool IsRequired);

public sealed record TaskParentOption(Guid? Id, string Name);
public sealed record TaskCategoryOption(Guid? Id, string Name);
public sealed record PriorityOption(TaskPriority Value, string Name);

public partial class TaskEditorWindow : Window
{
    public TaskEditResult? Result { get; private set; }

    public TaskEditorWindow(TaskService service, TaskItem? task = null, TaskItem? parent = null)
    {
        InitializeComponent();

        var parentOptions = new List<TaskParentOption> { new(null, "مهمة رئيسية (بدون أب)") };
        parentOptions.AddRange(service.GetTasks()
            .Where(x => x.ParentId is null && x.Id != task?.Id)
            .Select(x => new TaskParentOption(x.Id, x.Title)));
        CmbParent.ItemsSource = parentOptions;
        CmbParent.SelectedValue = task?.ParentId ?? parent?.Id;

        var categories = new List<TaskCategoryOption> { new(null, "بدون تصنيف") };
        categories.AddRange(service.GetCategories().Select(x => new TaskCategoryOption(x.Id, x.Name)));
        CmbCategory.ItemsSource = categories;
        CmbCategory.SelectedValue = task?.CategoryId;

        CmbPriority.ItemsSource = new[]
        {
            new PriorityOption(TaskPriority.Low, "منخفضة"),
            new PriorityOption(TaskPriority.Normal, "عادية"),
            new PriorityOption(TaskPriority.High, "عالية"),
            new PriorityOption(TaskPriority.Urgent, "عاجلة")
        };
        CmbPriority.SelectedValue = task?.Priority ?? TaskPriority.Normal;
        TxtTitle.Text = task?.Title ?? "";
        ChkRequired.IsChecked = task?.IsRequired ?? true;
        Loaded += (_, _) => TxtTitle.Focus();
    }

    private void Save_Click(object sender, RoutedEventArgs e)
    {
        var title = TxtTitle.Text.Trim();
        if (title.Length is < 1 or > 200)
        {
            MessageBox.Show("اكتب عنواناً من 1 إلى 200 محرف.", "Smart Focus",
                MessageBoxButton.OK, MessageBoxImage.Warning);
            TxtTitle.Focus();
            return;
        }

        Result = new TaskEditResult(
            title,
            CmbParent.SelectedValue is Guid parentId ? parentId : null,
            CmbCategory.SelectedValue is Guid categoryId ? categoryId : null,
            CmbPriority.SelectedValue is TaskPriority priority ? priority : TaskPriority.Normal,
            ChkRequired.IsChecked == true);
        DialogResult = true;
    }

    private void Cancel_Click(object sender, RoutedEventArgs e) => DialogResult = false;
}
