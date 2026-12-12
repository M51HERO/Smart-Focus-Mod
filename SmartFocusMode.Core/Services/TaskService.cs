using SmartFocusMode.Core.Models;
using SmartFocusMode.Core.Persistence;

namespace SmartFocusMode.Core.Services;

public sealed class TaskService(ITaskRepository repository, TimeProvider? timeProvider = null)
{
    private readonly TimeProvider _clock = timeProvider ?? TimeProvider.System;

    public IReadOnlyList<TaskItem> GetTasks(TaskFilter? filter = null) => repository.GetTasks(filter);
    public IReadOnlyList<TaskCategory> GetCategories() => repository.GetCategories();
    public IReadOnlyList<TaskEvent> GetEvents(int limit = 200) => repository.GetEvents(limit);
    public DashboardSummary GetDashboard() => repository.GetDashboard();
    public TaskItem? GetTask(Guid id) => repository.GetTask(id);

    public TaskItem CreateTask(
        string title,
        Guid? parentId = null,
        Guid? categoryId = null,
        TaskPriority priority = TaskPriority.Normal,
        bool isRequired = true)
    {
        var normalizedTitle = ValidateTitle(title);
        ValidatePriority(priority);
        ValidateCategory(categoryId);
        ValidateParent(parentId, null, isRequired, false);

        var now = _clock.GetUtcNow();
        var task = new TaskItem(Guid.NewGuid(), normalizedTitle, parentId, categoryId, priority,
            isRequired, false, now, now);
        repository.SaveTask(task,
        [
            CreateEvent(task.Id, "Created", $"Created task: {task.Title}", now)
        ]);
        return task;
    }

    public TaskItem UpdateTask(TaskItem proposed)
    {
        ArgumentNullException.ThrowIfNull(proposed);
        var current = repository.GetTask(proposed.Id)
            ?? throw new KeyNotFoundException("The task no longer exists.");
        var title = ValidateTitle(proposed.Title);
        ValidatePriority(proposed.Priority);
        ValidateCategory(proposed.CategoryId);
        ValidateParent(proposed.ParentId, proposed.Id, proposed.IsRequired, proposed.IsCompleted);

        var children = repository.GetTasks().Where(x => x.ParentId == proposed.Id).ToArray();
        if (proposed.ParentId.HasValue && children.Length > 0)
            throw new InvalidOperationException("A task with subtasks cannot be moved under another task.");
        if (proposed.IsRequired && proposed.IsCompleted && children.Any(x => x.IsRequired && !x.IsCompleted))
            throw new InvalidOperationException("Complete every required subtask before completing this required task.");

        var now = _clock.GetUtcNow();
        var updated = proposed with
        {
            Title = title,
            CreatedAt = current.CreatedAt,
            UpdatedAt = now,
            DeletedAt = null
        };

        var events = new List<TaskEvent>();
        if (!String.Equals(current.Title, updated.Title, StringComparison.Ordinal) ||
            current.ParentId != updated.ParentId)
            events.Add(CreateEvent(updated.Id, "Updated", "Task details changed.", now));
        if (current.Priority != updated.Priority)
            events.Add(CreateEvent(updated.Id, "PriorityChanged", $"Priority changed from {current.Priority} to {updated.Priority}.", now));
        if (current.CategoryId != updated.CategoryId)
            events.Add(CreateEvent(updated.Id, "CategoryChanged", "Task category changed.", now));
        if (current.IsRequired != updated.IsRequired)
            events.Add(CreateEvent(updated.Id, "RequirementChanged", updated.IsRequired ? "Task marked as required." : "Task marked as optional.", now));
        if (current.IsCompleted != updated.IsCompleted)
            events.Add(CreateEvent(updated.Id, updated.IsCompleted ? "Completed" : "Reopened",
                updated.IsCompleted ? "Task completed." : "Task reopened.", now));

        if (events.Count > 0)
            repository.SaveTask(updated, events);
        return updated;
    }

    public TaskItem SetCompleted(Guid taskId, bool completed)
    {
        var current = repository.GetTask(taskId)
            ?? throw new KeyNotFoundException("The task no longer exists.");
        if (current.IsCompleted == completed) return current;

        if (completed && current.IsRequired)
        {
            var pending = repository.GetTasks().FirstOrDefault(x =>
                x.ParentId == current.Id && x.IsRequired && !x.IsCompleted);
            if (pending is not null)
                throw new InvalidOperationException("Complete every required subtask before completing this required task.");
        }

        var now = _clock.GetUtcNow();
        var updated = current with { IsCompleted = completed, UpdatedAt = now };
        repository.SaveTask(updated,
        [
            CreateEvent(taskId, completed ? "Completed" : "Reopened",
                completed ? "Task completed." : "Task reopened.", now)
        ]);
        return updated;
    }

    public void SoftDeleteTask(Guid taskId)
    {
        if (repository.GetTask(taskId) is null)
            throw new KeyNotFoundException("The task no longer exists.");
        repository.SoftDeleteTask(taskId, _clock.GetUtcNow());
    }

    public TaskCategory CreateCategory(string name, string color)
    {
        var normalized = ValidateCategoryName(name);
        ValidateColor(color);
        var now = _clock.GetUtcNow();
        var category = new TaskCategory(Guid.NewGuid(), normalized, color.Trim().ToUpperInvariant(), now);
        repository.SaveCategory(category,
        [
            CreateEvent(null, "CategoryCreated", $"Created category: {category.Name}", now)
        ]);
        return category;
    }

    public TaskCategory UpdateCategory(TaskCategory proposed)
    {
        ArgumentNullException.ThrowIfNull(proposed);
        var current = repository.GetCategories().FirstOrDefault(x => x.Id == proposed.Id)
            ?? throw new KeyNotFoundException("The category no longer exists.");
        var name = ValidateCategoryName(proposed.Name);
        ValidateColor(proposed.Color);
        var updated = proposed with
        {
            Name = name,
            Color = proposed.Color.Trim().ToUpperInvariant(),
            CreatedAt = current.CreatedAt,
            DeletedAt = null
        };
        var details = current.Name == updated.Name && current.Color == updated.Color
            ? null
            : $"Category updated: {current.Name} → {updated.Name}.";
        if (details is not null)
            repository.SaveCategory(updated,
            [
                CreateEvent(null, "CategoryUpdated", details, _clock.GetUtcNow())
            ]);
        return updated;
    }

    public void DeleteCategory(Guid categoryId)
    {
        if (!repository.GetCategories().Any(x => x.Id == categoryId))
            throw new KeyNotFoundException("The category no longer exists.");
        repository.SoftDeleteCategory(categoryId, _clock.GetUtcNow());
    }

    private void ValidateCategory(Guid? categoryId)
    {
        if (categoryId.HasValue && !repository.GetCategories().Any(x => x.Id == categoryId.Value))
            throw new InvalidOperationException("Choose an active category.");
    }

    private void ValidateParent(Guid? parentId, Guid? taskId, bool isRequired, bool isCompleted)
    {
        if (!parentId.HasValue) return;
        if (taskId.HasValue && parentId.Value == taskId.Value)
            throw new InvalidOperationException("A task cannot be its own parent.");

        var parent = repository.GetTask(parentId.Value)
            ?? throw new InvalidOperationException("The selected parent task does not exist.");
        if (parent.ParentId.HasValue)
            throw new InvalidOperationException("Subtasks cannot contain another level of subtasks.");
        if (parent.IsRequired && parent.IsCompleted && isRequired && !isCompleted)
            throw new InvalidOperationException("Reopen the parent before adding an incomplete required subtask.");
    }

    private static string ValidateTitle(string title)
    {
        var normalized = title?.Trim() ?? "";
        if (normalized.Length is < 1 or > 200)
            throw new ArgumentException("Task title must contain between 1 and 200 characters.", nameof(title));
        return normalized;
    }

    private static string ValidateCategoryName(string name)
    {
        var normalized = name?.Trim() ?? "";
        if (normalized.Length is < 1 or > 60)
            throw new ArgumentException("Category name must contain between 1 and 60 characters.", nameof(name));
        return normalized;
    }

    private static void ValidateColor(string color)
    {
        var value = color?.Trim() ?? "";
        if (value.Length != 7 || value[0] != '#' || !value.Skip(1).All(Uri.IsHexDigit))
            throw new ArgumentException("Category color must be a six-digit hex color such as #176B63.", nameof(color));
    }

    private static void ValidatePriority(TaskPriority priority)
    {
        if (!Enum.IsDefined(priority))
            throw new ArgumentOutOfRangeException(nameof(priority));
    }

    private static TaskEvent CreateEvent(Guid? taskId, string type, string details, DateTimeOffset at) =>
        new(Guid.NewGuid(), taskId, type, details, at);
}
