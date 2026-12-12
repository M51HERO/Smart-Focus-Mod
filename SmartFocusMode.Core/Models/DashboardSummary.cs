namespace SmartFocusMode.Core.Models;

public sealed record DashboardSummary(
    int TotalTasks,
    int CompletedTasks,
    int RequiredRemaining,
    int HighPriorityOpen);
