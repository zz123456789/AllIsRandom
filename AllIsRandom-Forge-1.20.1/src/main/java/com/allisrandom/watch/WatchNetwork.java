package com.allisrandom.watch;

import com.allisrandom.AllIsRandom;
import com.allisrandom.client.WatchClientActions;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

import java.util.UUID;

/** Only a validated server item use can create a session. This protocol never transports NBT. */
public final class WatchNetwork
{
    private static final String VERSION = "1";
    private static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            ResourceLocation.fromNamespaceAndPath(AllIsRandom.MODID, "watch"), () -> VERSION,
            VERSION::equals, VERSION::equals);

    public static void register()
    {
        CHANNEL.messageBuilder(Request.class, 0, NetworkDirection.PLAY_TO_SERVER)
                .encoder(Request::write).decoder(Request::read)
                .consumerMainThread((request, ctx) -> {
                    ServerPlayer player = ctx.get().getSender();
                    if (player != null) ServerWatch.handle(player, request);
                }).add();
        CHANNEL.messageBuilder(State.class, 1, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(State::write).decoder(State::read)
                .consumerMainThread((state, ctx) -> WatchClientActions.receive(state)).add();
    }

    public static void notify(ServerPlayer player, State state)
    {
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), state);
    }

    public static void submit(Request request) { CHANNEL.sendToServer(request); }

    public record State(UUID session, UUID owner, boolean active, boolean copied)
    {
        private void write(FriendlyByteBuf buf)
        {
            buf.writeUUID(session);
            buf.writeUUID(owner);
            buf.writeBoolean(active);
            buf.writeBoolean(copied);
        }

        private static State read(FriendlyByteBuf buf)
        {
            return new State(buf.readUUID(), buf.readUUID(), buf.readBoolean(), buf.readBoolean());
        }
    }

    public record Request(UUID session, WatchAction action, UUID target, Vec3 pos, String typeId, double value)
    {
        private void write(FriendlyByteBuf buf)
        {
            buf.writeUUID(session);
            buf.writeEnum(action);
            buf.writeNullable(target, FriendlyByteBuf::writeUUID);
            buf.writeNullable(pos, (b, v) -> b.writeDouble(v.x).writeDouble(v.y).writeDouble(v.z));
            buf.writeUtf(typeId, 256);
            buf.writeDouble(value);
        }

        private static Request read(FriendlyByteBuf buf)
        {
            return new Request(buf.readUUID(), buf.readEnum(WatchAction.class),
                    buf.readNullable(FriendlyByteBuf::readUUID),
                    buf.readNullable(b -> new Vec3(b.readDouble(), b.readDouble(), b.readDouble())),
                    buf.readUtf(256), buf.readDouble());
        }
    }
}
