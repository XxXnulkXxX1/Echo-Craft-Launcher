using System.Diagnostics;
using System.Windows;
using System.Windows.Controls;

namespace SwiftCraftLauncher2.Pages;

public partial class MorePage : UserControl
{
    public MorePage()
    {
        InitializeComponent();
    }

    private void OpenRoot_Click(object sender, RoutedEventArgs e) => Open(App.Core.Paths.Root);

    private void OpenLogs_Click(object sender, RoutedEventArgs e) => Open(App.Core.Paths.Logs);

    private void OpenSite_Click(object sender, RoutedEventArgs e) =>
        OpenUrl("https://www.minecraft.net/zh-hans/store/minecraft-java-edition");

    private void OpenPcl_Click(object sender, RoutedEventArgs e) =>
        OpenUrl("https://github.com/Meloong-Git/PCL");

    /// <summary>手机版入口：直奔仓库里的手机版页面（含安装包下载与安装说明）。</summary>
    private const string MobilePageUrl =
        "https://github.com/XxXnulkXxX1/Echo-Craft-Launcher/blob/main/MOBILE.md";

    private void OpenMobile_Click(object sender, System.Windows.Input.MouseButtonEventArgs e) =>
        OpenUrl(MobilePageUrl);

    private static void Open(string path)
    {
        try
        {
            Process.Start(new ProcessStartInfo(path) { UseShellExecute = true });
        }
        catch (Exception ex)
        {
            SwiftCraftLauncher2.Dialogs.AppDialog.Alert(ex.Message, "打开目录");
        }
    }

    private static void OpenUrl(string url)
    {
        try
        {
            Process.Start(new ProcessStartInfo(url) { UseShellExecute = true });
        }
        catch (Exception ex)
        {
            SwiftCraftLauncher2.Dialogs.AppDialog.Alert(ex.Message, "打开链接");
        }
    }
}

