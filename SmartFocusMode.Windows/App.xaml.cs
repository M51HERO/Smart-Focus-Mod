using SmartFocusMode.Core.Persistence;
using SmartFocusMode.Core.Services;

namespace SmartFocusMode.Windows;

public partial class App : System.Windows.Application
{
    public TaskService TaskService { get; private set; } = null!;

    protected override void OnStartup(System.Windows.StartupEventArgs e)
    {
        base.OnStartup(e);
        var dataDirectory = Path.Combine(
            Environment.GetFolderPath(Environment.SpecialFolder.LocalApplicationData),
            "SmartFocusMode");
        Directory.CreateDirectory(dataDirectory);

        var repository = new SqliteTaskRepository(Path.Combine(dataDirectory, "tasks.db"));
        repository.Initialize();
        TaskService = new TaskService(repository);

        var window = new MainWindow();
        MainWindow = window;
        window.Show();
    }
}
