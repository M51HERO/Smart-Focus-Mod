using System.Globalization;
using Microsoft.Data.Sqlite;
using SmartFocusMode.Core.Models;

namespace SmartFocusMode.Core.Persistence;

public sealed class SqliteTaskRepository : ITaskRepository
{
    private readonly string _connectionString;

    public SqliteTaskRepository(string databasePath)
    {
        ArgumentException.ThrowIfNullOrWhiteSpace(databasePath);
        var fullPath = Path.GetFullPath(databasePath);
        Directory.CreateDirectory(Path.GetDirectoryName(fullPath)!);
        _connectionString = new SqliteConnectionStringBuilder
        {
            DataSource = fullPath,
            Mode = SqliteOpenMode.ReadWriteCreate,
            Cache = SqliteCacheMode.Shared,
            ForeignKeys = true,
            DefaultTimeout = 10
        }.ToString();
    }

    public void Initialize()
    {
        using var connection = Open();
        using var command = connection.CreateCommand();
        command.CommandText = """
            PRAGMA journal_mode = WAL;
            PRAGMA foreign_keys = ON;
            CREATE TABLE IF NOT EXISTS categories (
                id TEXT PRIMARY KEY NOT NULL,
                name TEXT NOT NULL,
                color TEXT NOT NULL,
                created_at TEXT NOT NULL,
                deleted_at TEXT NULL
            );
            CREATE UNIQUE INDEX IF NOT EXISTS ux_categories_active_name
                ON categories(name COLLATE NOCASE) WHERE deleted_at IS NULL;
            CREATE TABLE IF NOT EXISTS tasks (
                id TEXT PRIMARY KEY NOT NULL,
                title TEXT NOT NULL CHECK(length(trim(title)) BETWEEN 1 AND 200),
                parent_id TEXT NULL REFERENCES tasks(id),
                category_id TEXT NULL REFERENCES categories(id),
                priority INTEGER NOT NULL CHECK(priority BETWEEN 0 AND 3),
                is_required INTEGER NOT NULL CHECK(is_required IN (0, 1)),
                is_completed INTEGER NOT NULL CHECK(is_completed IN (0, 1)),
                created_at TEXT NOT NULL,
                updated_at TEXT NOT NULL,
                deleted_at TEXT NULL,
                CHECK(parent_id IS NULL OR parent_id <> id)
            );
            CREATE INDEX IF NOT EXISTS ix_tasks_active_parent ON tasks(parent_id) WHERE deleted_at IS NULL;
            CREATE INDEX IF NOT EXISTS ix_tasks_active_category ON tasks(category_id) WHERE deleted_at IS NULL;
            CREATE INDEX IF NOT EXISTS ix_tasks_active_status ON tasks(is_completed, is_required, priority) WHERE deleted_at IS NULL;
            CREATE TABLE IF NOT EXISTS task_events (
                id TEXT PRIMARY KEY NOT NULL,
                task_id TEXT NULL,
                event_type TEXT NOT NULL,
                details TEXT NOT NULL,
                occurred_at TEXT NOT NULL
            );
            CREATE INDEX IF NOT EXISTS ix_task_events_occurred ON task_events(occurred_at DESC);
            PRAGMA user_version = 1;
            """;
        command.ExecuteNonQuery();
    }

    public TaskItem? GetTask(Guid id)
    {
        using var connection = Open();
        using var command = connection.CreateCommand();
        command.CommandText = TaskSelect + " WHERE id = $id AND deleted_at IS NULL LIMIT 1;";
        command.Parameters.AddWithValue("$id", id.ToString("D"));
        using var reader = command.ExecuteReader();
        return reader.Read() ? ReadTask(reader) : null;
    }

    public IReadOnlyList<TaskItem> GetTasks(TaskFilter? filter = null)
    {
        filter ??= new TaskFilter();
        using var connection = Open();
        using var command = connection.CreateCommand();
        var where = new List<string> { "deleted_at IS NULL" };

        if (!String.IsNullOrWhiteSpace(filter.SearchText))
        {
            where.Add("instr(lower(title), lower($search)) > 0");
            command.Parameters.AddWithValue("$search", filter.SearchText.Trim());
        }
        if (filter.CategoryId.HasValue)
        {
            where.Add("category_id = $category");
            command.Parameters.AddWithValue("$category", filter.CategoryId.Value.ToString("D"));
        }
        if (filter.Priority.HasValue)
        {
            where.Add("priority = $priority");
            command.Parameters.AddWithValue("$priority", (int)filter.Priority.Value);
        }
        if (filter.IsRequired.HasValue)
        {
            where.Add("is_required = $required");
            command.Parameters.AddWithValue("$required", filter.IsRequired.Value ? 1 : 0);
        }
        if (filter.IsCompleted.HasValue)
        {
            where.Add("is_completed = $completed");
            command.Parameters.AddWithValue("$completed", filter.IsCompleted.Value ? 1 : 0);
        }

        command.CommandText = TaskSelect + " WHERE " + String.Join(" AND ", where) +
            " ORDER BY is_completed ASC, priority DESC, created_at ASC;";
        using var reader = command.ExecuteReader();
        var result = new List<TaskItem>();
        while (reader.Read()) result.Add(ReadTask(reader));
        return result;
    }

    public IReadOnlyList<TaskCategory> GetCategories()
    {
        using var connection = Open();
        using var command = connection.CreateCommand();
        command.CommandText = """
            SELECT id, name, color, created_at, deleted_at
            FROM categories WHERE deleted_at IS NULL ORDER BY name COLLATE NOCASE;
            """;
        using var reader = command.ExecuteReader();
        var result = new List<TaskCategory>();
        while (reader.Read())
            result.Add(new TaskCategory(
                Guid.Parse(reader.GetString(0)),
                reader.GetString(1),
                reader.GetString(2),
                ParseDate(reader.GetString(3)),
                reader.IsDBNull(4) ? null : ParseDate(reader.GetString(4))));
        return result;
    }

    public IReadOnlyList<TaskEvent> GetEvents(int limit = 200)
    {
        if (limit is < 1 or > 5000) throw new ArgumentOutOfRangeException(nameof(limit));
        using var connection = Open();
        using var command = connection.CreateCommand();
        command.CommandText = """
            SELECT id, task_id, event_type, details, occurred_at
            FROM task_events ORDER BY occurred_at DESC, id DESC LIMIT $limit;
            """;
        command.Parameters.AddWithValue("$limit", limit);
        using var reader = command.ExecuteReader();
        var result = new List<TaskEvent>();
        while (reader.Read())
            result.Add(new TaskEvent(
                Guid.Parse(reader.GetString(0)),
                reader.IsDBNull(1) ? null : Guid.Parse(reader.GetString(1)),
                reader.GetString(2),
                reader.GetString(3),
                ParseDate(reader.GetString(4))));
        return result;
    }

    public DashboardSummary GetDashboard()
    {
        using var connection = Open();
        using var command = connection.CreateCommand();
        command.CommandText = """
            SELECT
                COUNT(*),
                COALESCE(SUM(CASE WHEN is_completed = 1 THEN 1 ELSE 0 END), 0),
                COALESCE(SUM(CASE WHEN is_required = 1 AND is_completed = 0 THEN 1 ELSE 0 END), 0),
                COALESCE(SUM(CASE WHEN priority >= $high AND is_completed = 0 THEN 1 ELSE 0 END), 0)
            FROM tasks WHERE deleted_at IS NULL;
            """;
        command.Parameters.AddWithValue("$high", (int)TaskPriority.High);
        using var reader = command.ExecuteReader();
        if (!reader.Read()) return new DashboardSummary(0, 0, 0, 0);
        return new DashboardSummary(reader.GetInt32(0), reader.GetInt32(1), reader.GetInt32(2), reader.GetInt32(3));
    }

    public void SaveTask(TaskItem task, IReadOnlyCollection<TaskEvent> events)
    {
        using var connection = Open();
        using var transaction = connection.BeginTransaction();
        using (var command = connection.CreateCommand())
        {
            command.Transaction = transaction;
            command.CommandText = """
                INSERT INTO tasks(id, title, parent_id, category_id, priority, is_required, is_completed, created_at, updated_at, deleted_at)
                VALUES($id, $title, $parent, $category, $priority, $required, $completed, $created, $updated, $deleted)
                ON CONFLICT(id) DO UPDATE SET
                    title = excluded.title,
                    parent_id = excluded.parent_id,
                    category_id = excluded.category_id,
                    priority = excluded.priority,
                    is_required = excluded.is_required,
                    is_completed = excluded.is_completed,
                    updated_at = excluded.updated_at,
                    deleted_at = excluded.deleted_at;
                """;
            command.Parameters.AddWithValue("$id", task.Id.ToString("D"));
            command.Parameters.AddWithValue("$title", task.Title);
            command.Parameters.AddWithValue("$parent", DbValue(task.ParentId));
            command.Parameters.AddWithValue("$category", DbValue(task.CategoryId));
            command.Parameters.AddWithValue("$priority", (int)task.Priority);
            command.Parameters.AddWithValue("$required", task.IsRequired ? 1 : 0);
            command.Parameters.AddWithValue("$completed", task.IsCompleted ? 1 : 0);
            command.Parameters.AddWithValue("$created", FormatDate(task.CreatedAt));
            command.Parameters.AddWithValue("$updated", FormatDate(task.UpdatedAt));
            command.Parameters.AddWithValue("$deleted", DbValue(task.DeletedAt));
            command.ExecuteNonQuery();
        }
        InsertEvents(connection, transaction, events);
        transaction.Commit();
    }

    public void SoftDeleteTask(Guid id, DateTimeOffset deletedAt)
    {
        using var connection = Open();
        using var transaction = connection.BeginTransaction();
        var ids = new List<Guid> { id };
        using (var select = connection.CreateCommand())
        {
            select.Transaction = transaction;
            select.CommandText = "SELECT id FROM tasks WHERE parent_id = $id AND deleted_at IS NULL;";
            select.Parameters.AddWithValue("$id", id.ToString("D"));
            using var reader = select.ExecuteReader();
            while (reader.Read()) ids.Add(Guid.Parse(reader.GetString(0)));
        }

        foreach (var taskId in ids)
        {
            using var update = connection.CreateCommand();
            update.Transaction = transaction;
            update.CommandText = "UPDATE tasks SET deleted_at = $deleted, updated_at = $deleted WHERE id = $id AND deleted_at IS NULL;";
            update.Parameters.AddWithValue("$deleted", FormatDate(deletedAt));
            update.Parameters.AddWithValue("$id", taskId.ToString("D"));
            if (update.ExecuteNonQuery() == 0) continue;
            InsertEvents(connection, transaction,
            [
                new TaskEvent(Guid.NewGuid(), taskId, "Deleted", "Task soft-deleted; history retained.", deletedAt)
            ]);
        }
        transaction.Commit();
    }

    public void SaveCategory(TaskCategory category, IReadOnlyCollection<TaskEvent> events)
    {
        using var connection = Open();
        using var transaction = connection.BeginTransaction();
        using (var command = connection.CreateCommand())
        {
            command.Transaction = transaction;
            command.CommandText = """
                INSERT INTO categories(id, name, color, created_at, deleted_at)
                VALUES($id, $name, $color, $created, $deleted)
                ON CONFLICT(id) DO UPDATE SET name = excluded.name, color = excluded.color, deleted_at = excluded.deleted_at;
                """;
            command.Parameters.AddWithValue("$id", category.Id.ToString("D"));
            command.Parameters.AddWithValue("$name", category.Name);
            command.Parameters.AddWithValue("$color", category.Color);
            command.Parameters.AddWithValue("$created", FormatDate(category.CreatedAt));
            command.Parameters.AddWithValue("$deleted", DbValue(category.DeletedAt));
            command.ExecuteNonQuery();
        }
        InsertEvents(connection, transaction, events);
        transaction.Commit();
    }

    public void SoftDeleteCategory(Guid id, DateTimeOffset deletedAt)
    {
        using var connection = Open();
        using var transaction = connection.BeginTransaction();
        using (var updateCategory = connection.CreateCommand())
        {
            updateCategory.Transaction = transaction;
            updateCategory.CommandText = "UPDATE categories SET deleted_at = $deleted WHERE id = $id AND deleted_at IS NULL;";
            updateCategory.Parameters.AddWithValue("$deleted", FormatDate(deletedAt));
            updateCategory.Parameters.AddWithValue("$id", id.ToString("D"));
            if (updateCategory.ExecuteNonQuery() == 0)
                throw new KeyNotFoundException("The category no longer exists.");
        }

        var affected = new List<Guid>();
        using (var updateTasks = connection.CreateCommand())
        {
            updateTasks.Transaction = transaction;
            updateTasks.CommandText = "UPDATE tasks SET category_id = NULL, updated_at = $now WHERE category_id = $id AND deleted_at IS NULL RETURNING id;";
            updateTasks.Parameters.AddWithValue("$now", FormatDate(deletedAt));
            updateTasks.Parameters.AddWithValue("$id", id.ToString("D"));
            using var reader = updateTasks.ExecuteReader();
            while (reader.Read()) affected.Add(Guid.Parse(reader.GetString(0)));
        }

        var events = affected.Select(taskId =>
            new TaskEvent(Guid.NewGuid(), taskId, "CategoryChanged", "Category removed; task is now uncategorized.", deletedAt)).ToArray();
        InsertEvents(connection, transaction, events);
        InsertEvents(connection, transaction,
        [
            new TaskEvent(Guid.NewGuid(), null, "CategoryDeleted", $"Deleted category {id:D}.", deletedAt)
        ]);
        transaction.Commit();
    }

    private SqliteConnection Open()
    {
        var connection = new SqliteConnection(_connectionString);
        connection.Open();
        using var command = connection.CreateCommand();
        command.CommandText = "PRAGMA foreign_keys = ON;";
        command.ExecuteNonQuery();
        return connection;
    }

    private static void InsertEvents(SqliteConnection connection, SqliteTransaction transaction, IEnumerable<TaskEvent> events)
    {
        foreach (var taskEvent in events)
        {
            using var command = connection.CreateCommand();
            command.Transaction = transaction;
            command.CommandText = """
                INSERT INTO task_events(id, task_id, event_type, details, occurred_at)
                VALUES($id, $task, $type, $details, $occurred);
                """;
            command.Parameters.AddWithValue("$id", taskEvent.Id.ToString("D"));
            command.Parameters.AddWithValue("$task", DbValue(taskEvent.TaskId));
            command.Parameters.AddWithValue("$type", taskEvent.EventType);
            command.Parameters.AddWithValue("$details", taskEvent.Details);
            command.Parameters.AddWithValue("$occurred", FormatDate(taskEvent.OccurredAt));
            command.ExecuteNonQuery();
        }
    }

    private const string TaskSelect = """
        SELECT id, title, parent_id, category_id, priority, is_required, is_completed, created_at, updated_at, deleted_at
        FROM tasks
        """;

    private static TaskItem ReadTask(SqliteDataReader reader) => new(
        Guid.Parse(reader.GetString(0)),
        reader.GetString(1),
        reader.IsDBNull(2) ? null : Guid.Parse(reader.GetString(2)),
        reader.IsDBNull(3) ? null : Guid.Parse(reader.GetString(3)),
        (TaskPriority)reader.GetInt32(4),
        reader.GetInt32(5) == 1,
        reader.GetInt32(6) == 1,
        ParseDate(reader.GetString(7)),
        ParseDate(reader.GetString(8)),
        reader.IsDBNull(9) ? null : ParseDate(reader.GetString(9)));

    private static object DbValue(Guid? value) => value.HasValue ? value.Value.ToString("D") : DBNull.Value;
    private static object DbValue(DateTimeOffset? value) => value.HasValue ? FormatDate(value.Value) : DBNull.Value;
    private static string FormatDate(DateTimeOffset value) => value.ToUniversalTime().ToString("O", CultureInfo.InvariantCulture);
    private static DateTimeOffset ParseDate(string value) => DateTimeOffset.Parse(value, CultureInfo.InvariantCulture, DateTimeStyles.RoundtripKind);
}
