package com.allisrandom.client;

import com.allisrandom.AllIsRandom;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector4f;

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
        if (event.getStage() == RenderLevelStageEvent.Stage.AFTER_LEVEL)
        {
            try
            {
                VIEW.set(event.getPoseStack().last().pose());
                PROJECTION.set(event.getProjectionMatrix());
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
            Matrix4f invProjection = new Matrix4f(PROJECTION).invert();
            Vector4f nearClip = new Vector4f((float) nx, (float) ny, -1.0F, 1.0F);
            Vector4f farClip = new Vector4f((float) nx, (float) ny, 1.0F, 1.0F);
            invProjection.transform(nearClip);
            invProjection.transform(farClip);
            Vector3f near = new Vector3f(
                    nearClip.x() / nearClip.w(), nearClip.y() / nearClip.w(), nearClip.z() / nearClip.w());
            Vector3f far = new Vector3f(
                    farClip.x() / farClip.w(), farClip.y() / farClip.w(), farClip.z() / farClip.w());
            Vector3f dirCam = far.sub(near).normalize();

            // VIEW maps world offsets to camera space (rotation), so its
            // inverse rotates a camera-space direction back to world space.
            Matrix4f invView = new Matrix4f(VIEW).invert();
            Vector3f dirWorld = invView.transformDirection(dirCam);
            return new Vec3(dirWorld.x, dirWorld.y, dirWorld.z).normalize();
        }
        catch (Exception e)
        {
            return null;
        }
    }
}