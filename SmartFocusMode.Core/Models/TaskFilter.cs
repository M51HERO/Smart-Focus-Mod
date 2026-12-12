namespace SmartFocusMode.Core.Models;

public sealed record TaskFilter(
    string? SearchText = null,
    Guid? CategoryId = null,
    TaskPriority? Priority = null,
    bool? IsRequired = null,
    bool? IsCompleted = null);
