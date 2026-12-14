package com.allisrandom.watch;

import com.allisrandom.AllIsRandom;
import com.allisrandom.client.WatchClientActions;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

import java.util.UUID;

/** Only the server can start a watch. No player ID, NBT or arbitrary commands travel from clients. */
public final class WatchNetwork
{
    private WatchNetwork() {}

    public enum State { OPEN, HOLD, COPIED, CLOSE }

    public record Update(UUID session, State state) implements CustomPacketPayload
    {
        public static final Type<Update> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(AllIsRandom.MODID, "watch_update"));
        public static final StreamCodec<FriendlyByteBuf, Update> CODEC = StreamCodec.ofMember(Update::encode, Update::decode);

        @Override public Type<Update> type() { return TYPE; }

        private void encode(FriendlyByteBuf buf)
        {
            buf.writeUUID(session);
            buf.writeEnum(state);
        }

        private static Update decode(FriendlyByteBuf buf)
        {
            return new Update(buf.readUUID(), buf.readEnum(State.class));
        }
    }

    public record Request(UUID session, WatchAction action, UUID target, Vec3 pos, String typeId, double value)
            implements CustomPacketPayload
    {
        public static final Type<Request> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(AllIsRandom.MODID, "watch_request"));
        public static final StreamCodec<FriendlyByteBuf, Request> CODEC = StreamCodec.ofMember(Request::encode, Request::decode);

        @Override public Type<Request> type() { return TYPE; }

        private void encode(FriendlyByteBuf buf)
        {
            buf.writeUUID(session);
            buf.writeEnum(action);
            buf.writeBoolean(target != null);
            if (target != null) buf.writeUUID(target);
            buf.writeBoolean(pos != null);
            if (pos != null) buf.writeDouble(pos.x).writeDouble(pos.y).writeDouble(pos.z);
            buf.writeUtf(typeId, 256);
            buf.writeDouble(value);
        }

        private static Request decode(FriendlyByteBuf buf)
        {
            UUID session = buf.readUUID();
            WatchAction action = buf.readEnum(WatchAction.class);
            UUID target = buf.readBoolean() ? buf.readUUID() : null;
            Vec3 pos = buf.readBoolean() ? new Vec3(buf.readDouble(), buf.readDouble(), buf.readDouble()) : null;
            return new Request(session, action, target, pos, buf.readUtf(256), buf.readDouble());
        }
    }

    public static void register(RegisterPayloadHandlersEvent event)
    {
        // The default registrar dispatches on the appropriate logical main thread.
        var channel = event.registrar("1");
        channel.playToClient(Update.TYPE, Update.CODEC, (message, context) -> WatchClientActions.receive(message));
        channel.playToServer(Request.TYPE, Request.CODEC, (message, context) -> {
            if (context.player() instanceof ServerPlayer sender) WatchSessions.handle(sender, message);
        });
    }
}
