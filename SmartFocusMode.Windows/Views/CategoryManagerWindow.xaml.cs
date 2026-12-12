using System.Collections.ObjectModel;
using System.Windows;
using SmartFocusMode.Core.Models;
using SmartFocusMode.Core.Services;

namespace SmartFocusMode.Windows.Views;

public partial class CategoryManagerWindow : Window
{
    private readonly TaskService _service;
    private readonly ObservableCollection<TaskCategory> _categories = [];

    public CategoryManagerWindow(TaskService service)
    {
        InitializeComponent();
        _service = service;
        LstCategories.ItemsSource = _categories;
        RefreshCategories();
    }

    private void RefreshCategories(Guid? select = null)
    {
        _categories.Clear();
        foreach (var category in _service.GetCategories()) _categories.Add(category);
        if (select.HasValue)
            LstCategories.SelectedItem = _categories.FirstOrDefault(x => x.Id == select.Value);
    }

    private void Category_SelectionChanged(object sender, System.Windows.Controls.SelectionChangedEventArgs e)
    {
        if (LstCategories.SelectedItem is not TaskCategory category) return;
        TxtName.Text = category.Name;
        TxtColor.Text = category.Color;
    }

    private void New_Click(object sender, RoutedEventArgs e)
    {
        LstCategories.SelectedItem = null;
        TxtName.Clear();
        TxtColor.Text = "#176B63";
        TxtName.Focus();
    }

    private void Save_Click(object sender, RoutedEventArgs e)
    {
        try
        {
            if (LstCategories.SelectedItem is TaskCategory current)
            {
                var updated = _service.UpdateCategory(current with { Name = TxtName.Text, Color = TxtColor.Text });
                RefreshCategories(updated.Id);
            }
            else
            {
                var created = _service.CreateCategory(TxtName.Text, TxtColor.Text);
                RefreshCategories(created.Id);
            }
        }
        catch (Exception ex) when (ex is ArgumentException or Microsoft.Data.Sqlite.SqliteException)
        {
            MessageBox.Show("تعذر حفظ التصنيف. تأكد من الاسم واللون وعدم تكرار الاسم.\n" + ex.Message,
                "Smart Focus", MessageBoxButton.OK, MessageBoxImage.Warning);
        }
    }

    private void Delete_Click(object sender, RoutedEventArgs e)
    {
        if (LstCategories.SelectedItem is not TaskCategory category)
        {
            MessageBox.Show("حدد تصنيفاً أولاً.");
            return;
        }
        if (MessageBox.Show($"حذف التصنيف «{category.Name}»؟ ستبقى المهام دون تصنيف وسيبقى سجل الأحداث محفوظاً.",
            "تأكيد الحذف", MessageBoxButton.YesNo, MessageBoxImage.Warning) != MessageBoxResult.Yes) return;
        _service.DeleteCategory(category.Id);
        RefreshCategories();
        TxtName.Clear();
        TxtColor.Clear();
    }
}
