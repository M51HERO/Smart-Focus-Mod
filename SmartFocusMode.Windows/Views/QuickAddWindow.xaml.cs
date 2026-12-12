using System.Windows;
using SmartFocusMode.Core.Models;
using SmartFocusMode.Core.Services;

namespace SmartFocusMode.Windows.Views;

public partial class QuickAddWindow : Window
{
    private readonly TaskService _service;

    public QuickAddWindow(TaskService service)
    {
        InitializeComponent();
        _service = service;
        CmbPriority.ItemsSource = new[]
        {
            new PriorityOption(TaskPriority.Low, "منخفضة"),
            new PriorityOption(TaskPriority.Normal, "عادية"),
            new PriorityOption(TaskPriority.High, "عالية"),
            new PriorityOption(TaskPriority.Urgent, "عاجلة")
        };
        CmbPriority.SelectedValue = TaskPriority.Normal;
        Loaded += (_, _) => TxtTitle.Focus();
    }

    private void Save_Click(object sender, RoutedEventArgs e)
    {
        try
        {
            _service.CreateTask(TxtTitle.Text, priority:
                CmbPriority.SelectedValue is TaskPriority priority ? priority : TaskPriority.Normal,
                isRequired: ChkRequired.IsChecked == true);
            DialogResult = true;
        }
        catch (ArgumentException ex)
        {
            MessageBox.Show(ex.Message, "Smart Focus", MessageBoxButton.OK, MessageBoxImage.Warning);
            TxtTitle.Focus();
        }
    }

    private void Cancel_Click(object sender, RoutedEventArgs e) => DialogResult = false;
}
