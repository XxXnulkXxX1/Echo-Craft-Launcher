using System.Windows;
using System.Windows.Input;
using System.Windows.Media;
using System.Windows.Media.Animation;

namespace SwiftCraftLauncher2.Dialogs;

/// <summary>贴合应用配色的轻量弹窗，替代系统 MessageBox（系统弹窗是浅色、会和深色界面割裂）。</summary>
public partial class AppDialog : Window
{
    private static readonly Brush DangerBrush = new SolidColorBrush(Color.FromRgb(0xC8, 0x5A, 0x3C));
    private bool _confirmed;

    public AppDialog()
    {
        InitializeComponent();
        MouseLeftButtonDown += (_, e) =>
        {
            if (e.LeftButton == MouseButtonState.Pressed)
            {
                DragMove();
            }
        };
        Loaded += OnLoaded;
    }

    public static void Alert(string message, string title = "提示", bool warning = false)
    {
        var dialog = Create(title, message, "确定", null, warning);
        dialog.ShowDialog();
    }

    public static bool Confirm(string message, string title = "确认")
    {
        var dialog = Create(title, message, "确定", "取消", false);
        dialog.ShowDialog();
        return dialog._confirmed;
    }

    private static AppDialog Create(string title, string message, string okText, string? cancelText, bool warning)
    {
        var dialog = new AppDialog();
        var owner = Application.Current?.Windows.OfType<Window>().FirstOrDefault(w => w.IsActive)
                    ?? Application.Current?.MainWindow;
        if (owner is not null && owner != dialog)
        {
            dialog.Owner = owner;
        }
        dialog.TitleText.Text = title;
        dialog.MessageText.Text = message;
        dialog.OkButton.Content = okText;
        if (cancelText is null)
        {
            dialog.CancelButton.Visibility = Visibility.Collapsed;
        }
        else
        {
            dialog.CancelButton.Content = cancelText;
        }

        if (warning)
        {
            dialog.IconBox.Background = DangerBrush;
            dialog.IconText.Text = "!";
            dialog.OkButton.Background = DangerBrush;
        }
        else
        {
            dialog.IconText.Text = "i";
        }
        return dialog;
    }

    private void OnLoaded(object sender, RoutedEventArgs e)
    {
        // 入场：轻微放大 + 淡入，避免弹窗生硬弹出
        Shell.Opacity = 0;
        var fade = new DoubleAnimation(0, 1, TimeSpan.FromMilliseconds(180))
        {
            EasingFunction = new CubicEase { EasingMode = EasingMode.EaseOut }
        };
        var scale = new DoubleAnimation(0.96, 1, TimeSpan.FromMilliseconds(180))
        {
            EasingFunction = new CubicEase { EasingMode = EasingMode.EaseOut }
        };
        Shell.BeginAnimation(OpacityProperty, fade);
        Shell.RenderTransform.BeginAnimation(ScaleTransform.ScaleXProperty, scale);
        Shell.RenderTransform.BeginAnimation(ScaleTransform.ScaleYProperty, scale);
        OkButton.Focus();
    }

    private void Dialog_KeyDown(object sender, KeyEventArgs e)
    {
        if (e.Key == Key.Escape)
        {
            Cancel_Click(sender, e);
        }
    }

    private void Ok_Click(object sender, RoutedEventArgs e)
    {
        _confirmed = true;
        DialogResult = true;
    }

    private void Cancel_Click(object sender, RoutedEventArgs e)
    {
        _confirmed = false;
        DialogResult = false;
    }
}
