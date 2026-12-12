using Microsoft.VisualStudio.TestTools.UnitTesting;
using SmartFocusMode.Core.Models;
using SmartFocusMode.Core.Persistence;
using SmartFocusMode.Core.Services;

namespace SmartFocusMode.Tests;

[TestClass]
public sealed class TaskServiceTests
{
    private string _directory = null!;
    private TaskService _service = null!;

    [TestInitialize]
    public void Initialize()
    {
        _directory = Path.Combine(Path.GetTempPath(), "SmartFocusMode.Tests", Guid.NewGuid().ToString("N"));
        Directory.CreateDirectory(_directory);
        var repository = new SqliteTaskRepository(Path.Combine(_directory, "tasks.db"));
        repository.Initialize();
        _service = new TaskService(repository);
    }

    [TestCleanup]
    public void Cleanup()
    {
        if (Directory.Exists(_directory))
            Directory.Delete(_directory, recursive: true);
    }

    [TestMethod]
    public void CreateTask_PersistsAndFiltersByTextPriorityAndCategory()
    {
        var category = _service.CreateCategory("Study", "#176B63");
        var target = _service.CreateTask("Read architecture", categoryId: category.Id, priority: TaskPriority.High);
        _service.CreateTask("Buy groceries", priority: TaskPriority.Low, isRequired: false);

        var result = _service.GetTasks(new TaskFilter("ARCHITECTURE", category.Id, TaskPriority.High));

        Assert.AreEqual(1, result.Count);
        Assert.AreEqual(target.Id, result[0].Id);
        Assert.AreEqual("Read architecture", result[0].Title);
    }

    [TestMethod]
    public void RequiredParent_CannotCompleteUntilRequiredSubtasksAreComplete()
    {
        var parent = _service.CreateTask("Prepare report", isRequired: true);
        var child = _service.CreateTask("Collect evidence", parentId: parent.Id, isRequired: true);

        Assert.ThrowsException<InvalidOperationException>(() => _service.SetCompleted(parent.Id, true));
        _service.SetCompleted(child.Id, true);
        var completed = _service.SetCompleted(parent.Id, true);

        Assert.IsTrue(completed.IsCompleted);
    }

    [TestMethod]
    public void OptionalSubtask_DoesNotBlockRequiredParentCompletion()
    {
        var parent = _service.CreateTask("Prepare report", isRequired: true);
        _service.CreateTask("Optional formatting", parentId: parent.Id, isRequired: false);

        var completed = _service.SetCompleted(parent.Id, true);

        Assert.IsTrue(completed.IsCompleted);
    }

    [TestMethod]
    public void Parent_CannotContainMoreThanOneSubtaskLevel()
    {
        var parent = _service.CreateTask("Parent");
        var child = _service.CreateTask("Child", parentId: parent.Id);

        Assert.ThrowsException<InvalidOperationException>(() =>
            _service.CreateTask("Grandchild", parentId: child.Id));
    }

    [TestMethod]
    public void CompletedParent_CannotReceiveAnIncompleteRequiredSubtask()
    {
        var parent = _service.CreateTask("Parent");
        _service.SetCompleted(parent.Id, true);

        Assert.ThrowsException<InvalidOperationException>(() =>
            _service.CreateTask("Late required work", parentId: parent.Id, isRequired: true));
    }

    [TestMethod]
    public void TaskChanges_AreWrittenToEventHistory()
    {
        var category = _service.CreateCategory("Work", "#245C80");
        var task = _service.CreateTask("Draft", categoryId: category.Id, priority: TaskPriority.Low, isRequired: true);
        _service.UpdateTask(task with
        {
            Title = "Draft proposal",
            Priority = TaskPriority.High,
            IsRequired = false
        });
        _service.SetCompleted(task.Id, true);
        _service.SetCompleted(task.Id, false);

        var eventTypes = _service.GetEvents().Where(x => x.TaskId == task.Id)
            .Select(x => x.EventType).ToHashSet(StringComparer.Ordinal);

        CollectionAssert.IsSubsetOf(
            new[] { "Created", "Updated", "PriorityChanged", "RequirementChanged", "Completed", "Reopened" },
            eventTypes.ToArray());
    }

    [TestMethod]
    public void SoftDeleteParent_DeletesChildrenButKeepsAuditHistory()
    {
        var parent = _service.CreateTask("Parent");
        var child = _service.CreateTask("Child", parentId: parent.Id);

        _service.SoftDeleteTask(parent.Id);

        Assert.IsNull(_service.GetTask(parent.Id));
        Assert.IsNull(_service.GetTask(child.Id));
        Assert.AreEqual(0, _service.GetTasks().Count);
        Assert.AreEqual(2, _service.GetEvents().Count(x => x.EventType == "Deleted"));
    }

    [TestMethod]
    public void DeletingCategory_UnassignsTasksAndKeepsHistory()
    {
        var category = _service.CreateCategory("Work", "#245C80");
        var task = _service.CreateTask("Prepare demo", categoryId: category.Id);

        _service.DeleteCategory(category.Id);

        Assert.IsNull(_service.GetTask(task.Id)!.CategoryId);
        Assert.IsFalse(_service.GetCategories().Any(x => x.Id == category.Id));
        Assert.IsTrue(_service.GetEvents().Any(x => x.TaskId == task.Id && x.EventType == "CategoryChanged"));
    }

    [TestMethod]
    public void CreateTask_RejectsBlankOrOversizedTitle()
    {
        Assert.ThrowsException<ArgumentException>(() => _service.CreateTask("   "));
        Assert.ThrowsException<ArgumentException>(() => _service.CreateTask(new string('x', 201)));
    }

    [TestMethod]
    public void CategoryNamesAreValidatedAndColorsMustBeHex()
    {
        Assert.ThrowsException<ArgumentException>(() => _service.CreateCategory(" ", "#176B63"));
        Assert.ThrowsException<ArgumentException>(() => _service.CreateCategory("Work", "green"));
    }

    [TestMethod]
    public void DashboardCountsActiveCompletedAndRequiredTasks()
    {
        var first = _service.CreateTask("Required high", priority: TaskPriority.High, isRequired: true);
        _service.CreateTask("Optional low", priority: TaskPriority.Low, isRequired: false);
        _service.SetCompleted(first.Id, true);

        var dashboard = _service.GetDashboard();

        Assert.AreEqual(2, dashboard.TotalTasks);
        Assert.AreEqual(1, dashboard.CompletedTasks);
        Assert.AreEqual(0, dashboard.RequiredRemaining);
        Assert.AreEqual(0, dashboard.HighPriorityOpen);
    }

    [TestMethod]
    public void ParentWithChildren_CannotBeMovedUnderAnotherParent()
    {
        var firstParent = _service.CreateTask("First parent");
        var secondParent = _service.CreateTask("Second parent");
        _service.CreateTask("Existing child", parentId: firstParent.Id);

        Assert.ThrowsException<InvalidOperationException>(() =>
            _service.UpdateTask(firstParent with { ParentId = secondParent.Id }));
    }

    [TestMethod]
    public void CategoryNames_AreUniqueIgnoringCase()
    {
        _service.CreateCategory("Work", "#176B63");
        Assert.ThrowsException<Microsoft.Data.Sqlite.SqliteException>(() =>
            _service.CreateCategory("work", "#245C80"));
    }

    [TestMethod]
    public void StoredDates_RoundTripAsUtcOffsets()
    {
        var task = _service.CreateTask("Round trip");
        var reopenedRepository = new SqliteTaskRepository(Path.Combine(_directory, "tasks.db"));
        reopenedRepository.Initialize();

        var stored = reopenedRepository.GetTask(task.Id);

        Assert.IsNotNull(stored);
        Assert.AreEqual(task.CreatedAt.UtcTicks, stored.CreatedAt.UtcTicks);
    }

}
