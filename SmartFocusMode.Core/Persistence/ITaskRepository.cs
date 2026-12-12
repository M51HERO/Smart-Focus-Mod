using SmartFocusMode.Core.Models;

namespace SmartFocusMode.Core.Persistence;

public interface ITaskRepository
{
    void Initialize();
    TaskItem? GetTask(Guid id);
    IReadOnlyList<TaskItem> GetTasks(TaskFilter? filter = null);
    IReadOnlyList<TaskCategory> GetCategories();
    IReadOnlyList<TaskEvent> GetEvents(int limit = 200);
    DashboardSummary GetDashboard();
    void SaveTask(TaskItem task, IReadOnlyCollection<TaskEvent> events);
    void SoftDeleteTask(Guid id, DateTimeOffset deletedAt);
    void SaveCategory(TaskCategory category, IReadOnlyCollection<TaskEvent> events);
    void SoftDeleteCategory(Guid id, DateTimeOffset deletedAt);
}
