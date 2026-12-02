package dev.kizuna.bs3d.vanilla.smoke.mixin;

import io.netty.channel.ChannelHandlerContext;
import java.util.concurrent.TimeUnit;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.Packet;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 只给手势探针用：-Dvanilla.smoke.latency=<毫秒> 时每个连接收到的包都晚这么久才处理。
 * 单机世界里客户端和服务器各有一端连接，两头都晚，一来一回就是两倍延迟，和连远程服务器一样：
 * 客户端先按自己的预测改界面，服务器的结果晚到再纠正。包放回同一个 netty 事件循环，延迟一样，顺序不变。
 */
@Mixin(Connection.class)
public abstract class LatencyMixin {
    private static final long LATENCY_MILLIS = Long.getLong("vanilla.smoke.latency", 0L);
    private static final ThreadLocal<Boolean> DELIVERING = ThreadLocal.withInitial(() -> false);
    private static final java.util.concurrent.atomic.AtomicLong DELAYED = new java.util.concurrent.atomic.AtomicLong();

    @Shadow
    protected abstract void channelRead0(ChannelHandlerContext context, Packet<?> packet);

    @Inject(method = "channelRead0(Lio/netty/channel/ChannelHandlerContext;Lnet/minecraft/network/protocol/Packet;)V",
            at = @At("HEAD"), cancellable = true)
    private void bs3dVanillaSmoke$delay(ChannelHandlerContext context, Packet<?> packet, CallbackInfo callback) {
        if (LATENCY_MILLIS <= 0 || DELIVERING.get()) {
            return;
        }
        callback.cancel();
        long count = DELAYED.incrementAndGet();
        if (count == 1 || count % 5000 == 0) {
            System.out.println("INPUT_PROBE latency " + LATENCY_MILLIS + "ms delayed=" + count + " packet=" + packet.type());
        }
        context.channel().eventLoop().schedule(() -> {
            DELIVERING.set(true);
            try {
                channelRead0(context, packet);
            } finally {
                DELIVERING.set(false);
            }
        }, LATENCY_MILLIS, TimeUnit.MILLISECONDS);
    }
}
