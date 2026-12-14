package com.allisrandom.client;

import com.allisrandom.AllIsRandom;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import com.mojang.math.Matrix4f;
import com.mojang.math.Vector4f;

// Captures the exact view/projection matrices of the frame actually being
// rendered, so the time-stop screen can un-project the cursor from the
// screen plane back into the world with zero FOV guesswork: the projection
// matrix already contains the true FOV, aspect ratio, zoom and every FOV
// modifier (speed effect, flying, smooth transitions, bob tilt).
@Mod.EventBusSubscriber(modid = AllIsRandom.MODID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class TimeStopCapture
{
    private static final Matrix4f VIEW = new Matrix4f();
    private static final Matrix4f PROJECTION = new Matrix4f();
    private static Vec3 cameraPos = Vec3.ZERO;
    private static boolean valid = false;

    private TimeStopCapture()
    {
    }

    @SubscribeEvent
    public static void onRenderLevelStage(RenderLevelStageEvent event)
    {
        if (event.getStage() == RenderLevelStageEvent.Stage.AFTER_WEATHER)
        {
            try
            {
                VIEW.load(event.getPoseStack().last().pose());
                PROJECTION.load(event.getProjectionMatrix());
                cameraPos = event.getCamera().getPosition();
                valid = true;
            }
            catch (Exception e)
            {
                valid = false;
            }
        }
    }

    public static boolean valid()
    {
        return valid;
    }

    public static Vec3 cameraPos()
    {
        return cameraPos;
    }

    /**
     * World-space direction of the ray through the given cursor NDC point
     * (-1..1 both axes, up = +y). Un-projects two clip-space points (near
     * and far plane) with the inverted projection, then rotates the camera
     * space direction back to world space with the inverted view rotation.
     * Returns null if the captured matrices are unusable.
     */
    public static Vec3 rayFromNdc(double nx, double ny)
    {
        if (!valid)
        {
            return null;
        }
        try
        {
            Matrix4f invProjection = PROJECTION.copy();
            Matrix4f invView = VIEW.copy();
            if (!invProjection.invert() || !invView.invert())
            {
                return null;
            }
            Vector4f near = new Vector4f((float) nx, (float) ny, -1.0F, 1.0F);
            Vector4f far = new Vector4f((float) nx, (float) ny, 1.0F, 1.0F);
            near.transform(invProjection);
            far.transform(invProjection);
            if (near.w() == 0.0F || far.w() == 0.0F)
            {
                return null;
            }
            // Homogeneous w = 0 keeps camera translation out of a direction vector.
            Vector4f direction = new Vector4f(
                    far.x() / far.w() - near.x() / near.w(),
                    far.y() / far.w() - near.y() / near.w(),
                    far.z() / far.w() - near.z() / near.w(), 0.0F);
            direction.transform(invView);
            return new Vec3(direction.x(), direction.y(), direction.z()).normalize();
        }
        catch (Exception e)
        {
            return null;
        }
    }
}