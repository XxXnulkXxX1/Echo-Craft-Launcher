using System.IO;
using System.Windows;
using System.Windows.Threading;
using SwiftCraftLauncher2.Services;

namespace SwiftCraftLauncher2;

public partial class App : Application
{
    public static LauncherCore Core { get; private set; } = null!;

    protected override void OnStartup(StartupEventArgs e)
    {
        base.OnStartup(e);

        DispatcherUnhandledException += OnDispatcherUnhandledException;
        Core = new LauncherCore();
        // 先注入配色，再创建窗口；后续切换主题时整窗 DynamicResource 实时跟随
        ThemeManager.Apply(Core.Config);
        Core.LogLine($"启动器已就绪，数据目录：{Core.Paths.Root}");

        var window = new MainWindow();
        MainWindow = window;
        window.Show();
    }

    private void OnDispatcherUnhandledException(object sender, DispatcherUnhandledExceptionEventArgs e)
    {
        var ex = e.Exception;
        Core?.LogLine("出现未处理异常：" + ex.Message);
        try
        {
            // 完整堆栈写到数据目录下的 crash.txt，便于事后排查；弹窗只显示简短信息
            File.WriteAllText(Path.Combine(Core!.Paths.Root, "crash.txt"), ex.ToString());
        }
        catch
        {
            // 写崩溃日志失败不阻断弹窗
        }
        Dialogs.AppDialog.Alert(ex.Message, "出现了未处理的异常", true);
        e.Handled = true;
    }
}
