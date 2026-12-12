namespace SmartFocusMode.Core.Models;

public sealed record TaskEvent(
    Guid Id,
    Guid? TaskId,
    string EventType,
    string Details,
    DateTimeOffset OccurredAt);
