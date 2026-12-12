using Microsoft.Win32;

namespace SmartFocusMode.Windows.Infrastructure;

public static class StartupManager
{
    private const string RunKey = @"Software\Microsoft\Windows\CurrentVersion\Run";
    private const string ValueName = "SmartFocusMode";

    public static bool IsEnabled()
    {
        using var key = Registry.CurrentUser.OpenSubKey(RunKey, writable: false);
        return key?.GetValue(ValueName) is string;
    }

    public static void SetEnabled(bool enabled)
    {
        using var key = Registry.CurrentUser.CreateSubKey(RunKey, writable: true)
            ?? throw new InvalidOperationException("Could not open the current-user startup registry key.");
        if (!enabled)
        {
            key.DeleteValue(ValueName, throwOnMissingValue: false);
            return;
        }

        var executable = Environment.ProcessPath;
        if (String.IsNullOrWhiteSpace(executable))
            executable = Path.Combine(AppContext.BaseDirectory, "SmartFocusMode.Windows.exe");
        key.SetValue(ValueName, $"\"{executable}\"");
    }
}
