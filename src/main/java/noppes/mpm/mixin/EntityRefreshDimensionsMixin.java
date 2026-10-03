package noppes.mpm.mixin;

import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import noppes.mpm.client.ClientEventHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Re-applies the local player's model POV height as soon as vanilla resets it, instead of a tick later. */
@Mixin(value={Entity.class})
public class EntityRefreshDimensionsMixin {
    @Inject(at={@At(value="TAIL")}, method={"refreshDimensions"})
    private void mpm$reapplyCameraHeight(CallbackInfo ci) {
        if ((Object)this instanceof Player player && player == Minecraft.getInstance().player) {
            ClientEventHandler.applyCameraHeight(player);
        }
    }
}
