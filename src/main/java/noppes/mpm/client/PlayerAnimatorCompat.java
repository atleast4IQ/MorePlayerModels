package noppes.mpm.client;

import java.lang.reflect.Method;
import net.minecraft.world.entity.player.Player;

/**
 * Reflection-only Player Animator probe. While an animation is active its
 * CapeLayer mixin anchors the cape at the body part's position instead of the
 * vanilla origin, so cape layers must not re-apply MPM's body translation.
 */
public final class PlayerAnimatorCompat {
    private static final String ANIMATED_PLAYER_CLASS = "dev.kosmx.playerAnim.impl.IAnimatedPlayer";

    private static boolean initialized;
    private static boolean available;
    private static Class<?> animatedPlayer;
    private static Method getAnimation;
    private static Method isActive;

    private PlayerAnimatorCompat() {
    }

    /** Mirrors the condition Player Animator's CapeLayer mixin uses. */
    public static boolean isAnimating(Player player) {
        if (!initIfNeeded() || !animatedPlayer.isInstance(player)) {
            return false;
        }
        try {
            Object animation = getAnimation.invoke(player);
            return animation != null && (Boolean)isActive.invoke(animation);
        } catch (ReflectiveOperationException | RuntimeException exception) {
            available = false;
            return false;
        }
    }

    private static boolean initIfNeeded() {
        if (initialized) {
            return available;
        }
        initialized = true;
        try {
            animatedPlayer = Class.forName(ANIMATED_PLAYER_CLASS, false, PlayerAnimatorCompat.class.getClassLoader());
            getAnimation = animatedPlayer.getMethod("playerAnimator_getAnimation");
            isActive = getAnimation.getReturnType().getMethod("isActive");
            available = true;
        } catch (ReflectiveOperationException | LinkageError exception) {
            available = false;
        }
        return available;
    }
}
