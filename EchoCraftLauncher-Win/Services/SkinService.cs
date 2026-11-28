using System.IO;
using System.Text.Json;
using System.Windows;
using System.Windows.Media.Imaging;
using System.Windows.Media;

namespace SwiftCraftLauncher2.Services;

/// <summary>
/// 皮肤服务：本地导入皮肤 PNG、拉取正版账号皮肤，并把皮肤正面裁成头像。
/// 皮肤贴图规范：64×32（旧版）或 64×64（新版），面部位于 (8,8) 的 8×8 区域。
/// </summary>
public static class SkinService
{
    private const string ProfileEndpoint = "https://sessionserver.mojang.com/session/minecraft/profile/";

    /// <summary>内置可选的默认皮肤（头像为随程序打包的 64×64 正面头像）。</summary>
    public static readonly (string Id, string Name)[] DefaultSkins =
    {
        ("steve", "Steve"),
        ("alex", "Alex")
    };

    /// <summary>加载打包在内置资源里的默认头像。</summary>
    public static ImageSource? LoadBundled(string id)
    {
        try
        {
            var uri = new Uri($"pack://application:,,,/Assets/DefaultSkins/{id}.png", UriKind.Absolute);
            var bitmap = new BitmapImage(uri);
            bitmap.Freeze();
            return bitmap;
        }
        catch
        {
            return null;
        }
    }

    /// <summary>删除已保存的本地/正版皮肤文件，回到内置默认皮肤。</summary>
    public static void ClearSavedSkin()
    {
        try
        {
            if (File.Exists(App.Core.Paths.CurrentSkinFile))
            {
                File.Delete(App.Core.Paths.CurrentSkinFile);
            }
        }
        catch
        {
            // 删除失败不影响界面
        }
    }

    /// <summary>把外部皮肤文件复制到数据目录并落盘，source 为 local / msa。</summary>
    public static async Task SaveFromBytesAsync(byte[] bytes, string source, CancellationToken ct = default)
    {
        // 先在内存里解码，确认是合法皮肤贴图（尺寸必须是 64×32 或 64×64）
        using var probe = new MemoryStream(bytes);
        var probeImage = new BitmapImage();
        probeImage.BeginInit();
        probeImage.CacheOption = BitmapCacheOption.OnLoad;
        probeImage.StreamSource = probe;
        probeImage.EndInit();
        if (probeImage.PixelWidth != 64 || (probeImage.PixelHeight != 32 && probeImage.PixelHeight != 64))
        {
            throw new LauncherException($"皮肤尺寸必须是 64×32 或 64×64，当前为 {probeImage.PixelWidth}×{probeImage.PixelHeight}");
        }

        Directory.CreateDirectory(App.Core.Paths.SkinsDir);
        await File.WriteAllBytesAsync(App.Core.Paths.CurrentSkinFile, bytes, ct).ConfigureAwait(false);
        App.Core.Config.SkinSource = source;
        App.Core.SaveConfig();
    }

    /// <summary>根据正版账号的 UUID 拉取 Minecraft 皮肤并保存。</summary>
    public static async Task FetchMicrosoftAsync(AccountInfo account, CancellationToken ct = default)
    {
        if (account.Uuid.Length == 0)
        {
            throw new LauncherException("账号缺少 UUID，无法获取正版皮肤");
        }

        using var profile = await Net.GetJsonAsync(ProfileEndpoint + account.Uuid, ct).ConfigureAwait(false);
        if (!profile.RootElement.TryGetProperty("properties", out var props) || props.ValueKind != JsonValueKind.Array)
        {
            throw new LauncherException("正版资料里没有皮肤属性");
        }

        var texturesJson = "";
        foreach (var prop in props.EnumerateArray())
        {
            if (prop.TryGetProperty("name", out var name) && name.GetString() == "textures"
                && prop.TryGetProperty("value", out var value))
            {
                texturesJson = value.GetString() ?? "";
                break;
            }
        }
        if (texturesJson.Length == 0)
        {
            throw new LauncherException("正版资料里没有皮肤纹理");
        }

        // properties.value 是一段 Base64 编码的 JSON
        var decoded = Convert.FromBase64String(texturesJson);
        using var texturesDoc = JsonDocument.Parse(decoded);
        if (!texturesDoc.RootElement.TryGetProperty("textures", out var textures)
            || !textures.TryGetProperty("SKIN", out var skin)
            || !skin.TryGetProperty("url", out var urlElement))
        {
            throw new LauncherException("该账号当前没有设置皮肤");
        }

        var skinUrl = urlElement.GetString() ?? "";
        if (skinUrl.Length == 0)
        {
            throw new LauncherException("皮肤地址为空");
        }

        var bytes = await Net.GetBytesAsync(skinUrl, ct).ConfigureAwait(false);
        await SaveFromBytesAsync(bytes, "msa", ct).ConfigureAwait(false);
    }

    /// <summary>读取当前皮肤文件，裁出正面头像（含帽子层叠加）；没有文件时返回 null。</summary>
    public static ImageSource? LoadAvatar(string skinFile)
    {
        if (!File.Exists(skinFile))
        {
            return null;
        }

        try
        {
            using var stream = File.OpenRead(skinFile);
            var source = new BitmapImage();
            source.BeginInit();
            source.CacheOption = BitmapCacheOption.OnLoad;
            source.StreamSource = stream;
            source.EndInit();
            source.Freeze();

            if (source.PixelWidth != 64 || (source.PixelHeight != 32 && source.PixelHeight != 64))
            {
                return null;
            }

            // 面部 (8,8,8,8)，帽子层 (40,8,8,8)
            var face = new CroppedBitmap(source, new Int32Rect(8, 8, 8, 8));
            var hat = new CroppedBitmap(source, new Int32Rect(40, 8, 8, 8));

            var facePixels = new byte[8 * 8 * 4];
            var hatPixels = new byte[8 * 8 * 4];
            face.CopyPixels(facePixels, 8 * 4, 0);
            hat.CopyPixels(hatPixels, 8 * 4, 0);

            // 把帽子层按透明度叠加到面部上
            for (var i = 0; i < 8 * 8; i++)
            {
                var off = i * 4;
                var a = hatPixels[off + 3];
                if (a == 0)
                {
                    continue;
                }
                var ratio = a / 255.0;
                for (var c = 0; c < 3; c++)
                {
                    facePixels[off + c] = (byte)(hatPixels[off + c] * ratio + facePixels[off + c] * (1 - ratio));
                }
                facePixels[off + 3] = 255;
            }

            var avatar = new WriteableBitmap(8, 8, 96, 96, PixelFormats.Bgra32, null);
            avatar.Lock();
            avatar.WritePixels(new Int32Rect(0, 0, 8, 8), facePixels, 8 * 4, 0);
            avatar.Unlock();
            avatar.Freeze();
            return avatar;
        }
        catch
        {
            return null;
        }
    }
}
