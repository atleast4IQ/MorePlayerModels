/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  net.minecraft.client.Minecraft
 *  net.minecraft.client.player.AbstractClientPlayer
 *  net.minecraft.client.renderer.texture.AbstractTexture
 *  net.minecraft.client.renderer.texture.TextureManager
 *  net.minecraft.client.resources.DefaultPlayerSkin
 *  net.minecraft.resources.ResourceLocation
 *  net.minecraft.world.entity.player.Player
 */
package noppes.mpm.client;

import java.io.File;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.client.renderer.texture.MissingTextureAtlasSprite;
import net.minecraft.client.renderer.texture.TextureManager;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import noppes.mpm.LogWriter;
import noppes.mpm.ModelData;
import noppes.mpm.shared.client.ImageDownloadAlt;
import noppes.mpm.shared.client.ResourceDownloader;

public class SkinUtil {
    public static long lastSkinTick = -30L;
    public static final int MaxUrlTicks = 6;

    public static void loadPlayerResource(Player pl, ModelData data) {
        Minecraft minecraft = Minecraft.getInstance();
        data.textureObject = null;
        AbstractClientPlayer player = (AbstractClientPlayer)pl;
        if (data.url != null && !data.url.isEmpty()) {
            if (!data.url.startsWith("http://") && !data.url.startsWith("https://")) {
                ResourceLocation location;
                try {
                    location = ResourceLocation.parse(data.url);
                    data.textureObject = minecraft.getTextureManager().getTexture(location);
                }
                catch (Exception e) {
                    location = DefaultPlayerSkin.getDefaultTexture();
                }
                data.resourceLocation = location;
                data.resourceLoaded = true;
            } else {
                boolean noEntity = data.getEntity(pl) == null;
                ResourceLocation location = ResourceDownloader.getUrlResourceLocation(data.url, noEntity);
                File file = ResourceDownloader.getUrlFile(data.url, noEntity);
                // An in-flight download still needs its file; deleting it registers the default skin instead.
                if (file.exists() && !ResourceDownloader.contains(location)) {
                    file.delete();
                }
                data.textureObject = SkinUtil.loadTexture(data, file, location, DefaultPlayerSkin.getDefaultTexture(), data.url, noEntity);
            }
        }
    }

    private static AbstractTexture loadTexture(ModelData data, File file, ResourceLocation resource, ResourceLocation def, String par1Str, boolean fix64) {
        TextureManager texturemanager = Minecraft.getInstance().getTextureManager();
        AbstractTexture object = texturemanager.getTexture(resource, null);
        // A texture whose upload failed is downloaded again; re-entering the URL used to reuse it forever.
        if (!(object instanceof ImageDownloadAlt download && download.uploaded)) {
            data.resourceLoading = resource;
            ResourceDownloader.load(new ImageDownloadAlt(file, par1Str, resource, def, fix64, () -> {
                // A reload during the download asks again with an equal location; that request is skipped, so this one must count.
                if (resource.equals(data.resourceLoading)) {
                    data.resourceLoaded = true;
                    data.resourceLocation = resource;
                }
            }));
        } else {
            data.resourceLoaded = true;
            data.resourceLocation = resource;
        }
        return object;
    }

    public static synchronized void load(ModelData data, Player player) {
        if (!data.resourceInit && lastSkinTick > 6L) {
            data.resourceInit = true;
            SkinUtil.loadPlayerResource(player, data);
            lastSkinTick = 0L;
        }
    }

    /** Returns MPM's downloaded skin when one is ready, otherwise vanilla's skin. */
    public static ResourceLocation getTexture(AbstractClientPlayer player) {
        ModelData data = ModelData.get((Player)player);
        SkinUtil.load(data, (Player)player);
        ResourceLocation texture = SkinUtil.readyTexture(data);
        return texture != null ? texture : player.getSkin().texture();
    }

    /** MPM's skin once its texture is registered and uploaded, otherwise null so callers use vanilla's skin. */
    public static ResourceLocation readyTexture(ModelData data) {
        if (!data.resourceLoaded || data.resourceLocation == null) {
            return null;
        }
        AbstractTexture texture = Minecraft.getInstance().getTextureManager().getTexture(data.resourceLocation, null);
        if (texture == null || texture == MissingTextureAtlasSprite.getTexture()) {
            // Drawing an unregistered location maps it to the shared missing texture; download it again instead.
            if (data.url.startsWith("http")) {
                data.resourceInit = false;
                data.resourceLoaded = false;
            }
            return null;
        }
        return texture instanceof ImageDownloadAlt download && !download.uploaded ? null : data.resourceLocation;
    }

    public static void reloadSkins() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) {
            return;
        }
        for (net.minecraft.world.entity.player.Player rawPlayer : mc.level.players()) {
            if (!(rawPlayer instanceof AbstractClientPlayer player)) continue;
            ModelData data = ModelData.get((Player)player);
            if (!data.url.isEmpty()) {
                LogWriter.info("Reload skin of " + player.getName().getString() + ": " + data.url + " loaded=" + data.resourceLoaded + " at " + data.resourceLocation + ": "
                        + (data.resourceLocation == null ? "-" : ImageDownloadAlt.describe(mc.getTextureManager().getTexture(data.resourceLocation, null))));
            }
            data.resourceLoaded = false;
            data.resourceInit = false;
            data.webapiInit = false;
            data.webapiActive = false;
            if (data.resourceLocation == null) continue;
            // Only free MPM's own downloads: releasing the shared missing texture turns every missing texture black until restart.
            if (mc.getTextureManager().getTexture(data.resourceLocation, null) instanceof ImageDownloadAlt) {
                mc.getTextureManager().release(data.resourceLocation);
            }
            data.resourceLocation = null;
        }
    }
}
