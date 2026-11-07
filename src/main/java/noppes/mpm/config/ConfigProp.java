/*
 * Decompiled with CFR 0.152.
 */
package noppes.mpm.config;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

@Retention(value=RetentionPolicy.RUNTIME)
@Target(value={ElementType.FIELD})
public @interface ConfigProp {
    public String name() default "";

    public String info() default "";

    /** A server sends its value to players as their default for this setting. */
    public boolean serverDefault() default true;
}

