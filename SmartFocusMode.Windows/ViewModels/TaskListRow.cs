using SmartFocusMode.Core.Models;

namespace SmartFocusMode.Windows.ViewModels;

public sealed record TaskListRow(
    TaskItem Task,
    string DisplayTitle,
    string CategoryName,
    string PriorityName,
    string RequirementName,
    string StatusName,
    string UpdatedAt);
