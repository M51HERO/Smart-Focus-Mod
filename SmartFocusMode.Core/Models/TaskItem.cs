namespace SmartFocusMode.Core.Models;

public sealed record TaskItem(
    Guid Id,
    string Title,
    Guid? ParentId,
    Guid? CategoryId,
    TaskPriority Priority,
    bool IsRequired,
    bool IsCompleted,
    DateTimeOffset CreatedAt,
    DateTimeOffset UpdatedAt,
    DateTimeOffset? DeletedAt = null);
