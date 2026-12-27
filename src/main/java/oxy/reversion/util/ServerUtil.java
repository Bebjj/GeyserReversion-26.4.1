package oxy.reversion.util;

import io.netty.channel.ChannelFuture;
import io.netty.channel.ChannelInitializer;
import org.geysermc.geyser.GeyserImpl;
import org.geysermc.geyser.network.netty.GeyserServer;

import java.lang.reflect.Field;
import java.lang.reflect.Method;

public class ServerUtil {
    public static void restartWithInitializer() {
    GeyserImpl geyser = GeyserImpl.getInstance();
    restartWithInitializer(geyser, null);
    }

    private static GeyserServer getGeyserServerReflect(GeyserImpl geyser) {
        try {
            for (String name : new String[]{"geyserServer", "getGeyserServer"}) {
                try {
                    Method m = GeyserImpl.class.getDeclaredMethod(name);
                    m.setAccessible(true);
                    return (GeyserServer) m.invoke(geyser);
                } catch (NoSuchMethodException ignored) {
                }
            }
            Field f = GeyserImpl.class.getDeclaredField("geyserServer");
            f.setAccessible(true);
            return (GeyserServer) f.get(geyser);
        } catch (ReflectiveOperationException e) {
            throw new RuntimeException("Failed to access GeyserServer via reflection", e);
        }
    }

    public static void restartWithInitializer(GeyserImpl geyser, ChannelInitializer<?> initializer) {
        try {
            GeyserServer server = getGeyserServerReflect(geyser);

            // Попытка получить ChannelFuture из GeyserServer через Reflection
            Field futureField = null;
            for (Field f : GeyserServer.class.getDeclaredFields()) {
                if (ChannelFuture.class.isAssignableFrom(f.getType())) {
                    futureField = f;
                    break;
                }
            }

            if (futureField != null) {
                futureField.setAccessible(true);
                ChannelFuture oldFuture = (ChannelFuture) futureField.get(server);
                if (oldFuture != null && oldFuture.channel() != null) {
                    oldFuture.channel().close().syncUninterruptibly();
                }
            }

            // Перезапуск слушателя с новым ChannelInitializer, если доступен метод start
            for (Method m : GeyserServer.class.getDeclaredMethods()) {
                if (m.getName().equals("start") && m.getParameterCount() == 1) {
                    m.setAccessible(true);
                    m.invoke(server, geyser.config().bedrock().port());
                    return;
                }
            }
        } catch (Exception e) {
            throw new RuntimeException("Failed to restart GeyserServer with custom initializer", e);
        }
    }
}
