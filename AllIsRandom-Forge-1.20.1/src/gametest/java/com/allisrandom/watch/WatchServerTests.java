package com.allisrandom.watch;

import com.allisrandom.AllIsRandom;
import com.allisrandom.registry.ModItems;
import com.mojang.authlib.GameProfile;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.game.ServerboundMovePlayerPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.UUID;

import static com.allisrandom.watch.WatchAction.*;

@GameTestHolder(AllIsRandom.MODID)
@PrefixGameTestTemplate(false)
public final class WatchServerTests
{
    private static ServerPlayer join(GameTestHelper t, String name)
    {
        var level = t.getLevel();
        var server = level.getServer();
        var player = new ServerPlayer(server, level, new GameProfile(UUID.randomUUID(), name));
        Connection connection = new Connection(PacketFlow.SERVERBOUND);
        // Forge's login hooks require a Netty pipeline even for fake players.
        new io.netty.channel.embedded.EmbeddedChannel(connection);
        server.getPlayerList().placeNewPlayer(connection, player);
        player.setGameMode(GameType.SURVIVAL);
        player.setPos(Vec3.atBottomCenterOf(t.absolutePos(new BlockPos(1, 1, 1))));
        return player;
    }

    @GameTest(template = "empty", batch = "server_watch")
    public static void twoHoldersAndWorldTicks(GameTestHelper t)
    {
        var level = t.getLevel();
        var server = level.getServer();
        var owner = join(t, "watch_first");
        var other = join(t, "watch_second");
        try
        {
            t.assertTrue(!ServerWatch.begin(owner), "Requires held item");
            owner.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(ModItems.RANDOM_WATCH.get()));
            other.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.RANDOM_WATCH.get()));
            owner.setGameMode(GameType.SPECTATOR);
            t.assertTrue(!ServerWatch.begin(owner), "No spectator activation");
            owner.setGameMode(GameType.SURVIVAL);
            var cow = t.spawnWithNoFreeWill(EntityType.COW, 1, 1, 1);
            t.assertTrue(ServerWatch.begin(owner), "A non-OP offhand watch can start time stop");
            UUID session = ServerWatch.activeSession(server);
            t.assertTrue(!ServerWatch.begin(other), "Second holder cannot take over");
            var release = new WatchNetwork.Request(session, RELEASE, null, null, "", 0);
            ServerWatch.handle(other, release);
            ServerWatch.handle(owner, new WatchNetwork.Request(UUID.randomUUID(), RELEASE, null, null, "", 0));
            t.assertTrue(ServerWatch.frozen(server), "Session and sender are both checked");
            var pos = other.position();
            other.connection.handleMovePlayer(new ServerboundMovePlayerPacket.Pos(pos.x + 4, pos.y, pos.z, true));
            t.assertTrue(other.position().equals(pos), "Other player stays still");
            long clock = level.getGameTime();
            int age = cow.tickCount;
            for (int i = 0; i < 5; i++) level.tick(() -> true);
            t.assertTrue(level.getGameTime() == clock && cow.tickCount == age, "World and mob ticks really stopped");
            var edit = new WatchNetwork.Request(session, HEALTH, cow.getUUID(), null, "", 75);
            ServerWatch.handle(other, edit);
            t.assertTrue(cow.getHealth() == 10, "Second holder cannot edit");
            ServerWatch.handle(owner, edit);
            t.assertTrue(cow.getHealth() == 75, "Owner edits during time stop");
            ServerWatch.handle(owner, new WatchNetwork.Request(session, KILL, other.getUUID(), null, "", 0));
            t.assertTrue(other.isAlive(), "Other players are never editable");
            ServerWatch.handle(owner, release);
            level.tick(() -> true);
            t.assertTrue(!ServerWatch.frozen(server) && level.getGameTime() > clock && cow.tickCount > age, "Release resumes simulation");
            t.assertTrue(ServerWatch.begin(other), "Second holder may start a new session");
            ServerWatch.handle(owner, release);
            t.assertTrue(ServerWatch.frozen(server), "Old release cannot close newer session");
            ServerWatch.onLogout(new net.minecraftforge.event.entity.player.PlayerEvent.PlayerLoggedOutEvent(other));
            t.assertTrue(!ServerWatch.frozen(server), "Owner disconnect resumes the world");
        }
        finally
        {
            var release = new WatchNetwork.Request(ServerWatch.activeSession(server), RELEASE, null, null, "", 0);
            ServerWatch.handle(owner, release);
            ServerWatch.handle(other, release);
            server.getPlayerList().remove(owner);
            server.getPlayerList().remove(other);
            ((io.netty.channel.embedded.EmbeddedChannel) owner.connection.connection.channel()).finishAndReleaseAll();
            ((io.netty.channel.embedded.EmbeddedChannel) other.connection.connection.channel()).finishAndReleaseAll();
        }
        t.succeed();
    }
}
