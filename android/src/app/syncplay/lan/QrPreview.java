package app.syncplay.lan;

import android.app.Activity;
import android.graphics.ImageFormat;
import android.hardware.Camera;
import android.view.Surface;
import android.view.SurfaceHolder;
import android.view.SurfaceView;

import com.google.zxing.BinaryBitmap;
import com.google.zxing.PlanarYUVLuminanceSource;
import com.google.zxing.ReaderException;
import com.google.zxing.common.HybridBinarizer;
import com.google.zxing.qrcode.QRCodeReader;

import java.io.IOException;
import java.net.URI;
import java.util.List;
import java.util.function.Consumer;

@SuppressWarnings("deprecation")
final class QrPreview extends SurfaceView implements SurfaceHolder.Callback {
    private final Activity activity;
    private final Consumer<URI> onResult;
    private final Runnable onFailure;
    private final QRCodeReader reader = new QRCodeReader();
    private final Runnable sample = this::requestSample;
    private Camera camera;
    private boolean autofocus;
    private long nextFocus;
    private Camera.Size size;

    QrPreview(Activity activity, Consumer<URI> onResult, Runnable onFailure) {
        super(activity);
        this.activity = activity;
        this.onResult = onResult;
        this.onFailure = onFailure;
        getHolder().addCallback(this);
    }

    @Override public void surfaceCreated(SurfaceHolder holder) {
        try {
            Camera.CameraInfo info = new Camera.CameraInfo();
            int id = rearCamera(info);
            camera = Camera.open(id);
            Camera.Parameters params = camera.getParameters();
            params.setPreviewFormat(ImageFormat.NV21);
            Camera.Size preview = params.getPreviewSize();
            for (Camera.Size candidate : params.getSupportedPreviewSizes()) {
                if (Math.abs(candidate.width - 960) < Math.abs(preview.width - 960)) preview = candidate;
            }
            params.setPreviewSize(preview.width, preview.height);
            List<String> focus = params.getSupportedFocusModes();
            if (focus != null && focus.contains(Camera.Parameters.FOCUS_MODE_CONTINUOUS_PICTURE))
                params.setFocusMode(Camera.Parameters.FOCUS_MODE_CONTINUOUS_PICTURE);
            else if (focus != null && focus.contains(Camera.Parameters.FOCUS_MODE_CONTINUOUS_VIDEO))
                params.setFocusMode(Camera.Parameters.FOCUS_MODE_CONTINUOUS_VIDEO);
            else if (focus != null && focus.contains(Camera.Parameters.FOCUS_MODE_AUTO)) {
                autofocus=true;
                params.setFocusMode(Camera.Parameters.FOCUS_MODE_AUTO);
            }
            camera.setParameters(params);
            size = camera.getParameters().getPreviewSize();
            camera.setPreviewDisplay(holder);
            camera.setDisplayOrientation(previewRotation(info));
            camera.setErrorCallback((error, source) -> fail());
            camera.startPreview();
            requestSample();
        } catch (IOException | RuntimeException exception) {
            fail();
        }
    }

    private int rearCamera(Camera.CameraInfo info) {
        for (int id = 0; id < Camera.getNumberOfCameras(); id++) {
            Camera.getCameraInfo(id, info);
            if (info.facing == Camera.CameraInfo.CAMERA_FACING_BACK) return id;
        }
        Camera.getCameraInfo(0, info);
        return 0;
    }

    private int previewRotation(Camera.CameraInfo info) {
        int rotation = activity.getWindowManager().getDefaultDisplay().getRotation();
        int degrees = rotation == Surface.ROTATION_90 ? 90 : rotation == Surface.ROTATION_180 ? 180 :
                rotation == Surface.ROTATION_270 ? 270 : 0;
        return info.facing == Camera.CameraInfo.CAMERA_FACING_FRONT
                ? (360 - (info.orientation + degrees) % 360) % 360
                : (info.orientation - degrees + 360) % 360;
    }

    private void requestSample() {
        try {
            if (camera!=null && autofocus && android.os.SystemClock.elapsedRealtime()>nextFocus) {
                nextFocus=android.os.SystemClock.elapsedRealtime()+1500;
                try { camera.autoFocus((ok,cam)->{}); } catch(RuntimeException ignored) {}
            }
            if (camera != null) camera.setOneShotPreviewCallback(this::decode);
        } catch (RuntimeException exception) {
            fail();
        }
    }

    private void decode(byte[] data, Camera source) {
        if (source != camera) return;
        final int width=size.width, height=size.height;
        if(data==null || data.length<width*height){postDelayed(sample,150);return;}
        new Thread(()->{
            URI found=null;
            for(boolean inverted:new boolean[]{false,true}){
                try{
                    PlanarYUVLuminanceSource pixels=new PlanarYUVLuminanceSource(data,width,height,0,0,width,height,false);
                    BinaryBitmap frame=new BinaryBitmap(new HybridBinarizer(inverted?pixels.invert():pixels));
                    found=SessionLink.parse(reader.decode(frame,java.util.Collections.singletonMap(
                        com.google.zxing.DecodeHintType.TRY_HARDER,true)).getText());
                    if(found!=null)break;
                }catch(ReaderException | RuntimeException ignored) { }
            }
            final URI result=found;
            post(()->{
                if(camera!=source)return;
                if(result!=null){close();onResult.accept(result);}
                else postDelayed(sample,120);
            });
        },"SyncPlay QR").start();
    }

    private void fail() {
        close();
        post(onFailure);
    }

    @Override public void surfaceChanged(SurfaceHolder holder, int format, int width, int height) { }

    @Override public void surfaceDestroyed(SurfaceHolder holder) { close(); }

    void close() {
        removeCallbacks(sample);
        if (camera == null) return;
        Camera closing = camera;
        camera = null;
        closing.release();
    }
}
