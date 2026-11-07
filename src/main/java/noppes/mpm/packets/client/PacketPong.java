/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  net.minecraft.network.RegistryFriendlyByteBuf
 *  net.minecraftforge.network.NetworkEvent$Context
 */
package noppes.mpm.packets.client;

import java.util.HashMap;
import java.util.Map;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import noppes.mpm.MorePlayerModels;
import noppes.mpm.client.ClientProxy;
import noppes.mpm.client.SkinUtil;
import noppes.mpm.client.gui.GuiCreationScreenInterface;

public class PacketPong implements CustomPacketPayload {
    public static final CustomPacketPayload.Type<PacketPong> TYPE = new CustomPacketPayload.Type<>(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("moreplayermodels", "pong"));
    public static final StreamCodec<RegistryFriendlyByteBuf, PacketPong> STREAM_CODEC = StreamCodec.of(PacketPong::encode, PacketPong::decode);

    @Override
    public CustomPacketPayload.Type<? extends CustomPacketPayload> type() { return TYPE; }
    private static final StreamCodec<ByteBuf, Map<String, String>> DEFAULTS_CODEC = ByteBufCodecs.map(HashMap::new, ByteBufCodecs.STRING_UTF8, ByteBufCodecs.STRING_UTF8);
    public final int version;
    public final Map<String, String> defaults;

    public PacketPong(int version, Map<String, String> defaults) {
        this.version = version;
        this.defaults = defaults;
    }

    public static void encode(RegistryFriendlyByteBuf buf, PacketPong msg) {
        buf.writeInt(msg.version);
        DEFAULTS_CODEC.encode(buf, msg.defaults);
    }

    public static PacketPong decode(RegistryFriendlyByteBuf buf) {
        return new PacketPong(buf.readInt(), DEFAULTS_CODEC.decode(buf));
    }

    public static void handle(PacketPong msg, IPayloadContext ctx) {
        ctx.enqueueWork(() -> {
            if (msg.version == MorePlayerModels.Version) {
                MorePlayerModels.HasServerSide = true;
                GuiCreationScreenInterface.Message = "";
            } else if (msg.version < MorePlayerModels.Version) {
                MorePlayerModels.HasServerSide = false;
                GuiCreationScreenInterface.Message = "message.lowerversion";
            } else if (msg.version > MorePlayerModels.Version) {
                MorePlayerModels.HasServerSide = false;
                GuiCreationScreenInterface.Message = "message.higherversion";
            }
            if (MorePlayerModels.instance.configLoader.applyServerDefaults(msg.defaults)) {
                // Same refresh the config screen does for these settings.
                ClientProxy.fixModels();
                SkinUtil.reloadSkins();
            }
        });
    }
}

