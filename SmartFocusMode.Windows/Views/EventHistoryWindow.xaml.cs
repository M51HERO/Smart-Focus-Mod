using System.Windows;
using SmartFocusMode.Core.Services;

namespace SmartFocusMode.Windows.Views;

public partial class EventHistoryWindow : Window
{
    public EventHistoryWindow(TaskService service)
    {
        InitializeComponent();
        EventsGrid.ItemsSource = service.GetEvents(1000);
    }
}
