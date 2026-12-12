using System.Runtime.InteropServices;
using System.Windows;
using System.Windows.Interop;
using Forms = System.Windows.Forms;
using SmartFocusMode.Core.Models;
using SmartFocusMode.Core.Services;
using SmartFocusMode.Windows.Infrastructure;
using SmartFocusMode.Windows.ViewModels;

namespace SmartFocusMode.Windows;

public partial class MainWindow : Window
{
    private const int HotkeyId = 0x5346;
    private const int WmHotkey = 0x0312;
    private const uint ModAlt = 0x0001;
    private const uint ModControl = 0x0002;
    private const uint VirtualKeyN = 0x4E;

    private readonly TaskService _service;
    private readonly MainViewModel _viewModel;
    private readonly Forms.NotifyIcon _trayIcon;
    private HwndSource? _source;
    private bool _hotkeyRegistered;
    private bool _exitRequested;
    private bool _initializing;
    private bool _refreshingFilters;

    public MainWindow()
    {
        InitializeComponent();
        _service = ((App)System.Windows.Application.Current).TaskService;
        _viewModel = new MainViewModel(_service);
        DataContext = _viewModel;

        _initializing = true;
        ChkAutoStart.IsChecked = StartupManager.IsEnabled();
        _initializing = false;

        _trayIcon = CreateTrayIcon();
        SourceInitialized += RegisterQuickAddHotkey;
        StateChanged += (_, _) =>
        {
            if (WindowState == WindowState.Minimized) Hide();
        };
        Closing += MainWindow_Closing;
    }

    private void RefreshTasks()
    {
        var categoryId = CmbCategory.SelectedValue is Guid id ? id : (Guid?)null;
        _refreshingFilters = true;
        try
        {
            _viewModel.Refresh(TxtSearch.Text, CmbPriority.SelectedIndex,
                CmbRequirement.SelectedIndex, CmbStatus.SelectedIndex, categoryId);
            if (categoryId.HasValue) CmbCategory.SelectedValue = categoryId.Value;
            else CmbCategory.SelectedIndex = 0;
        }
        finally
        {
            _refreshingFilters = false;
        }
    }

    private void Filter_Changed(object sender, System.Windows.Controls.SelectionChangedEventArgs e)
    {
        if (IsLoaded && !_refreshingFilters) RefreshTasks();
    }

    private void Filter_Changed(object sender, System.Windows.Controls.TextChangedEventArgs e)
    {
        if (IsLoaded && !_refreshingFilters) RefreshTasks();
    }

    private void ClearFilters_Click(object sender, RoutedEventArgs e)
    {
        _refreshingFilters = true;
        try
        {
            TxtSearch.Clear();
            CmbPriority.SelectedIndex = CmbRequirement.SelectedIndex = CmbStatus.SelectedIndex = CmbCategory.SelectedIndex = 0;
        }
        finally
        {
            _refreshingFilters = false;
        }
        RefreshTasks();
    }

    private void AddTask_Click(object sender, RoutedEventArgs e) => OpenTaskEditor();
    private void EditTask_Click(object sender, RoutedEventArgs e)
    {
        if (_viewModel.SelectedTask is null) { ShowMessage("حدد مهمة أولاً."); return; }
        OpenTaskEditor(_viewModel.SelectedTask.Task);
    }

    private void AddSubtask_Click(object sender, RoutedEventArgs e)
    {
        var selected = _viewModel.SelectedTask?.Task;
        if (selected is null) { ShowMessage("حدد المهمة الرئيسية أولاً."); return; }
        if (selected.ParentId.HasValue) { ShowMessage("المهام الفرعية لا تحتوي مستوى فرعياً آخر."); return; }
        OpenTaskEditor(parent: selected);
    }

    private void OpenTaskEditor(TaskItem? task = null, TaskItem? parent = null)
    {
        var dialog = new TaskEditorWindow(_service, task, parent) { Owner = this };
        if (dialog.ShowDialog() != true || dialog.Result is null) return;
        try
        {
            if (task is null)
                _service.CreateTask(dialog.Result.Title, dialog.Result.ParentId, dialog.Result.CategoryId,
                    dialog.Result.Priority, dialog.Result.IsRequired);
            else
                _service.UpdateTask(task with
                {
                    Title = dialog.Result.Title,
                    ParentId = dialog.Result.ParentId,
                    CategoryId = dialog.Result.CategoryId,
                    Priority = dialog.Result.Priority,
                    IsRequired = dialog.Result.IsRequired
                });
            RefreshTasks();
            _viewModel.SetStatus(task is null ? "تمت إضافة المهمة." : "تم حفظ التعديلات.");
        }
        catch (Exception ex) when (ex is ArgumentException or InvalidOperationException or Microsoft.Data.Sqlite.SqliteException)
        {
            ShowMessage(ex.Message);
        }
    }

    private void ToggleCompleted_Click(object sender, RoutedEventArgs e)
    {
        var task = _viewModel.SelectedTask?.Task;
        if (task is null) { ShowMessage("حدد مهمة أولاً."); return; }
        try
        {
            _service.SetCompleted(task.Id, !task.IsCompleted);
            RefreshTasks();
            _viewModel.SetStatus(task.IsCompleted ? "أُعيد فتح المهمة." : "اكتملت المهمة.");
        }
        catch (Exception ex) when (ex is InvalidOperationException or KeyNotFoundException)
        {
            ShowMessage(ex.Message);
        }
    }

    private void DeleteTask_Click(object sender, RoutedEventArgs e)
    {
        var task = _viewModel.SelectedTask?.Task;
        if (task is null) { ShowMessage("حدد مهمة أولاً."); return; }
        var answer = MessageBox.Show(
            "سيتم حذف المهمة ومهامها الفرعية حذفاً منطقياً مع الاحتفاظ بسجل الأحداث. هل تريد المتابعة؟",
            "تأكيد الحذف", MessageBoxButton.YesNo, MessageBoxImage.Warning);
        if (answer != MessageBoxResult.Yes) return;
        _service.SoftDeleteTask(task.Id);
        RefreshTasks();
        _viewModel.SetStatus("حُذفت المهمة مع الاحتفاظ بالسجل.");
    }

    private void Categories_Click(object sender, RoutedEventArgs e)
    {
        new CategoryManagerWindow(_service) { Owner = this }.ShowDialog();
        RefreshTasks();
    }

    private void History_Click(object sender, RoutedEventArgs e) =>
        new EventHistoryWindow(_service) { Owner = this }.ShowDialog();

    private void Floating_Click(object sender, RoutedEventArgs e) => OpenFloatingWindow();

    private void AutoStart_Changed(object sender, RoutedEventArgs e)
    {
        if (_initializing || !IsLoaded) return;
        try
        {
            StartupManager.SetEnabled(ChkAutoStart.IsChecked == true);
            _viewModel.SetStatus(ChkAutoStart.IsChecked == true
                ? "سيبدأ التطبيق مع Windows."
                : "أُلغي التشغيل التلقائي.");
        }
        catch (Exception ex)
        {
            _initializing = true;
            ChkAutoStart.IsChecked = StartupManager.IsEnabled();
            _initializing = false;
            ShowMessage("تعذر تحديث إعداد التشغيل التلقائي: " + ex.Message);
        }
    }

    private void RegisterQuickAddHotkey(object? sender, EventArgs e)
    {
        var handle = new WindowInteropHelper(this).Handle;
        _source = HwndSource.FromHwnd(handle);
        _source?.AddHook(WindowProc);
        _hotkeyRegistered = RegisterHotKey(handle, HotkeyId, ModControl | ModAlt, VirtualKeyN);
        if (!_hotkeyRegistered)
            _viewModel.SetStatus("تعذر تسجيل Ctrl+Alt+N؛ يمكنك استخدام Quick Add من أيقونة Tray.");
        else
            _viewModel.SetStatus("اختصار الإضافة السريعة: Ctrl+Alt+N.");
    }

    private IntPtr WindowProc(IntPtr hwnd, int message, IntPtr wParam, IntPtr lParam, ref bool handled)
    {
        if (message == WmHotkey && wParam.ToInt32() == HotkeyId)
        {
            OpenQuickAdd();
            handled = true;
        }
        return IntPtr.Zero;
    }

    private void OpenQuickAdd()
    {
        var dialog = new QuickAddWindow(_service);
        dialog.ShowDialog();
        RefreshTasks();
    }

    private void OpenFloatingWindow()
    {
        var window = new FloatingTasksWindow(_service);
        window.Show();
    }

    private Forms.NotifyIcon CreateTrayIcon()
    {
        var icon = new Forms.NotifyIcon
        {
            Text = "Smart Focus",
            Icon = System.Drawing.SystemIcons.Application,
            Visible = true
        };
        var menu = new Forms.ContextMenuStrip();
        menu.Items.Add("فتح Smart Focus", null, (_, _) => Dispatcher.Invoke(ShowMainWindow));
        menu.Items.Add("إضافة سريعة", null, (_, _) => Dispatcher.Invoke(OpenQuickAdd));
        menu.Items.Add("المهام المطلوبة", null, (_, _) => Dispatcher.Invoke(OpenFloatingWindow));
        menu.Items.Add(new Forms.ToolStripSeparator());
        menu.Items.Add("خروج", null, (_, _) => Dispatcher.Invoke(ExitApplication));
        icon.ContextMenuStrip = menu;
        icon.DoubleClick += (_, _) => Dispatcher.Invoke(ShowMainWindow);
        return icon;
    }

    private void ShowMainWindow()
    {
        Show();
        WindowState = WindowState.Normal;
        Activate();
    }

    private void MainWindow_Closing(object? sender, System.ComponentModel.CancelEventArgs e)
    {
        if (!_exitRequested)
        {
            e.Cancel = true;
            Hide();
            _trayIcon.ShowBalloonTip(1800, "Smart Focus", "ما زال التطبيق يعمل في منطقة الإعلام.", Forms.ToolTipIcon.Info);
        }
    }

    private void ExitApplication()
    {
        _exitRequested = true;
        if (_hotkeyRegistered)
        {
            UnregisterHotKey(new WindowInteropHelper(this).Handle, HotkeyId);
            _hotkeyRegistered = false;
        }
        _trayIcon.Visible = false;
        _trayIcon.Dispose();
        _source?.RemoveHook(WindowProc);
        System.Windows.Application.Current.Shutdown();
    }

    private static void ShowMessage(string message) =>
        MessageBox.Show(message, "Smart Focus", MessageBoxButton.OK, MessageBoxImage.Information);

    [DllImport("user32.dll", SetLastError = true)]
    private static extern bool RegisterHotKey(IntPtr hWnd, int id, uint fsModifiers, uint vk);

    [DllImport("user32.dll", SetLastError = true)]
    private static extern bool UnregisterHotKey(IntPtr hWnd, int id);
}
