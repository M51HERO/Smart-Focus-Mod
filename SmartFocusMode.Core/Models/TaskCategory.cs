namespace SmartFocusMode.Core.Models;

public sealed record TaskCategory(
    Guid Id,
    string Name,
    string Color,
    DateTimeOffset CreatedAt,
    DateTimeOffset? DeletedAt = null);
