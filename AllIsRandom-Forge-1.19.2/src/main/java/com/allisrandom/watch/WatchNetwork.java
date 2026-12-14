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

/** The client sends intent only. Targets and the clipboard are resolved by the owning server. */
public final class WatchNetwork
{
    private static final String PROTOCOL = "1";
    private static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            new ResourceLocation(AllIsRandom.MODID, "watch"), () -> PROTOCOL, PROTOCOL::equals, PROTOCOL::equals);

    private WatchNetwork() {}

    public static void register()
    {
        CHANNEL.messageBuilder(Request.class, 0, NetworkDirection.PLAY_TO_SERVER)
                .encoder(Request::write).decoder(Request::read)
                .consumerMainThread((request, context) -> WatchSessions.handle(context.get().getSender(), request))
                .add();
        CHANNEL.messageBuilder(Status.class, 1, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(Status::write).decoder(Status::read)
                .consumerMainThread((status, context) -> WatchClientActions.receive(status))
                .add();
    }

    public static void request(Request request)
    {
        CHANNEL.sendToServer(request);
    }

    static void notifyPlayer(ServerPlayer player, Status status)
    {
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), status);
    }

    public record Status(UUID session, boolean frozen, boolean owner, boolean canPaste)
    {
        void write(FriendlyByteBuf out)
        {
            out.writeUUID(session);
            out.writeBoolean(frozen);
            out.writeBoolean(owner);
            out.writeBoolean(canPaste);
        }

        static Status read(FriendlyByteBuf in)
        {
            return new Status(in.readUUID(), in.readBoolean(), in.readBoolean(), in.readBoolean());
        }
    }

    public record Request(UUID session, WatchAction action, UUID target, Vec3 pos, String typeId, double value)
    {
        void write(FriendlyByteBuf out)
        {
            out.writeUUID(session);
            out.writeEnum(action);
            out.writeBoolean(target != null);
            if (target != null) out.writeUUID(target);
            out.writeBoolean(pos != null);
            if (pos != null)
            {
                out.writeDouble(pos.x);
                out.writeDouble(pos.y);
                out.writeDouble(pos.z);
            }
            out.writeUtf(typeId, 256);
            out.writeDouble(value);
        }

        static Request read(FriendlyByteBuf in)
        {
            UUID session = in.readUUID();
            WatchAction action = in.readEnum(WatchAction.class);
            UUID target = in.readBoolean() ? in.readUUID() : null;
            Vec3 pos = in.readBoolean() ? new Vec3(in.readDouble(), in.readDouble(), in.readDouble()) : null;
            return new Request(session, action, target, pos, in.readUtf(256), in.readDouble());
        }
    }
}
