package com.lifecare.cordova.mediacapture;

import android.content.Context;
import android.content.res.Configuration;
import android.graphics.Color;
import android.graphics.Matrix;
import android.graphics.SurfaceTexture;
import android.hardware.display.DisplayManager;
import android.hardware.camera2.CameraAccessException;
import android.hardware.camera2.CameraCaptureSession;
import android.hardware.camera2.CameraCharacteristics;
import android.hardware.camera2.CameraDevice;
import android.hardware.camera2.CameraManager;
import android.hardware.camera2.CameraMetadata;
import android.hardware.camera2.CaptureRequest;
import android.hardware.camera2.params.StreamConfigurationMap;
import android.media.AudioManager;
import android.media.CamcorderProfile;
import android.media.MediaRecorder;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.fragment.app.FragmentActivity;
import android.os.Bundle;
import android.util.Log;
import android.util.Size;
import android.view.Display;
import android.view.Gravity;
import android.view.Surface;
import android.view.TextureView;
import android.view.View;
import android.view.WindowManager;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import android.widget.RelativeLayout;

import static android.media.MediaRecorder.OutputFormat.MPEG_4;

import android.content.Intent;
import android.view.MotionEvent;

import android.widget.LinearLayout;
import android.widget.TextView;
import com.google.android.material.floatingactionbutton.FloatingActionButton;

import android.content.res.ColorStateList;


public class MainActivity extends FragmentActivity {

    private Size previewsize;

    private AutoFitTextureView textureView;
    private CameraDevice cameraDevice;
    private CaptureRequest.Builder previewBuilder;
    private CameraCaptureSession previewSession;
    private MediaRecorder recorder;
    private boolean isRecordingVideo = false;
    private boolean isRecordingPaused= false;
    private final Handler cameraHandler = new Handler(Looper.getMainLooper());
    private DisplayManager displayManager;
    private boolean resumed;
    private boolean cameraOpening;
    private int cameraGeneration;
    private int sensorOrientation;
    private int recordingRotation;
    private String lastRecordedFileUrl;
    private FloatingActionButton recordVideoButton;
    private FloatingActionButton cancelButton;
    private FloatingActionButton recordAudioButton;
    private FloatingActionButton pauseRecordingButton;
    private FloatingActionButton stopRecordingButton;
    private FloatingActionButton flashLightButton;
    private long recordedMillis;
    private long recordingResumedAt;
    private int videoMaxLengthInSeconds;
    private ViewSizeCalculator viewSizeCalculator;
    private TextView recordLengthTextView;

    // ids of image resources for buttons
    int ic_flash_off_black_24dp;
    int ic_flash_on_black_24dp;
    int ic_mic_black_24dp;
    int ic_mic_off_white_24dp;
    int ic_pause_black_24dp;
    int ic_radio_button_checked_black_24dp;
    int ic_stop_black_24dp;    

    private Boolean isAudioMuted = false;
    private boolean isFlashLightOn = false;

    static final String EXTRA_CAPTURE_ERROR = "capture_error";

    @Override
    public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        hideSystemViews();
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {

        viewSizeCalculator = new ViewSizeCalculator();

        super.onCreate(savedInstanceState);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED);
        
        displayManager = (DisplayManager) getSystemService(Context.DISPLAY_SERVICE);
        hideSystemViews();

        Intent intent = getIntent();
        videoMaxLengthInSeconds = intent.getIntExtra("VIDEO_MAX_LENGTH", 60);
        CreateLayout();
        
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    private void CreateLayout() {

        RelativeLayout relLayout = new RelativeLayout(this);
        relLayout.setBackgroundColor(Color.BLACK);
        RelativeLayout.LayoutParams relLayoutParam = new RelativeLayout.LayoutParams(RelativeLayout.LayoutParams.MATCH_PARENT, RelativeLayout.LayoutParams.MATCH_PARENT);
        relLayoutParam.addRule(RelativeLayout.CENTER_IN_PARENT, RelativeLayout.TRUE);
        textureView = new AutoFitTextureView(this);
        textureView.setLayoutParams(relLayoutParam);
        relLayout.addView(textureView);

        relLayout.setOnTouchListener(new View.OnTouchListener() {
            public boolean onTouch(View v, MotionEvent event) {
                // ... Respond to touch events
                hideSystemViews();
                return true;
            }
        });

        int video_cancel_btn = getResources().getIdentifier("video_cancel_btn","id", getPackageName());
        int video_record_btn = getResources().getIdentifier("video_record_btn","id", getPackageName());
        int video_record_audio_btn = getResources().getIdentifier("video_record_audio_btn","id", getPackageName());
        int video_pause_btn = getResources().getIdentifier("video_pause_btn","id", getPackageName());
        int video_stop_btn = getResources().getIdentifier("video_stop_btn","id", getPackageName());
        int video_flashlight_btn = getResources().getIdentifier("video_flashlight_btn","id", getPackageName());

        ic_flash_off_black_24dp = getResources().getIdentifier("ic_flash_off_black_24dp", "drawable", getPackageName());
        ic_flash_on_black_24dp = getResources().getIdentifier("ic_flash_on_black_24dp", "drawable", getPackageName());
        ic_mic_black_24dp = getResources().getIdentifier("ic_mic_black_24dp", "drawable", getPackageName());
        ic_mic_off_white_24dp = getResources().getIdentifier("ic_mic_off_white_24dp", "drawable", getPackageName());
        ic_pause_black_24dp = getResources().getIdentifier("ic_pause_black_24dp", "drawable", getPackageName());
        ic_radio_button_checked_black_24dp = getResources().getIdentifier("ic_radio_button_checked_black_24dp", "drawable", getPackageName());
        ic_stop_black_24dp = getResources().getIdentifier("ic_stop_black_24dp", "drawable", getPackageName());


        LinearLayout topButtonPanel = new LinearLayout(this);
        RelativeLayout.LayoutParams topButtonPanelParams = new RelativeLayout.LayoutParams(RelativeLayout.LayoutParams.MATCH_PARENT, RelativeLayout.LayoutParams.WRAP_CONTENT);
        topButtonPanelParams.addRule(RelativeLayout.ALIGN_PARENT_TOP);
        topButtonPanelParams.topMargin = dp(16);
        topButtonPanelParams.leftMargin = dp(16);
        topButtonPanel.setOrientation(LinearLayout.VERTICAL);
        topButtonPanel.setGravity(Gravity.LEFT);
        topButtonPanel.setLayoutParams(topButtonPanelParams);

        flashLightButton = new FloatingActionButton(this);
        flashLightButton.setAlpha(0.66f);
        flashLightButton.setSize(1);
        flashLightButton.setId(video_flashlight_btn);
        flashLightButton.setImageResource(ic_flash_off_black_24dp);
        flashLightButton.setBackgroundTintList(ColorStateList.valueOf(Color.argb(75,30,30,30)));
        RelativeLayout.LayoutParams flashLightButtonLayoutParams = new RelativeLayout.LayoutParams(RelativeLayout.LayoutParams.WRAP_CONTENT, RelativeLayout.LayoutParams.WRAP_CONTENT);
        flashLightButtonLayoutParams.addRule(RelativeLayout.ALIGN_PARENT_LEFT);
        flashLightButton.setLayoutParams(flashLightButtonLayoutParams);
        flashLightButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                isFlashLightOn = !isFlashLightOn;
                turnFlashlight(isFlashLightOn);

                if (isFlashLightOn) {
                    flashLightButton.setImageResource(ic_flash_on_black_24dp);
                }
                else{
                    flashLightButton.setImageResource(ic_flash_off_black_24dp);
                }

            }
        });

        topButtonPanel.addView(flashLightButton);
        relLayout.addView(topButtonPanel);


        LinearLayout controlPanel = new LinearLayout(this);
        RelativeLayout.LayoutParams controlPanelParams = new RelativeLayout.LayoutParams(RelativeLayout.LayoutParams.MATCH_PARENT, RelativeLayout.LayoutParams.WRAP_CONTENT);
        controlPanelParams.addRule(RelativeLayout.ALIGN_PARENT_BOTTOM);
        controlPanelParams.bottomMargin = dp(24);
        controlPanel.setOrientation(LinearLayout.VERTICAL);
        controlPanel.setLayoutParams(controlPanelParams);
        controlPanel.setGravity(Gravity.CENTER_HORIZONTAL);
        controlPanel.setVisibility(View.INVISIBLE);

        LinearLayout buttonContainer = new LinearLayout(this);
        LinearLayout.LayoutParams containerParams = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        buttonContainer.setGravity(Gravity.CENTER);
        buttonContainer.setLayoutParams(containerParams);

        cancelButton = new FloatingActionButton(this);
        cancelButton.setAlpha(0.66f);
        cancelButton.setSize(1);
        cancelButton.setId(video_cancel_btn);
        cancelButton.setImageResource(android.R.drawable.ic_menu_close_clear_cancel);
        cancelButton.setBackgroundTintList(ColorStateList.valueOf(Color.argb(75,30,30,30)));
        cancelButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                cancelActivity();
            }
        });

        recordVideoButton = new FloatingActionButton(this);
        setRecordButtonReady(false);
        recordVideoButton.setSize(1);
        recordVideoButton.setId(video_record_btn);
        recordVideoButton.setImageResource(ic_radio_button_checked_black_24dp);
        recordVideoButton.setBackgroundTintList(ColorStateList.valueOf(Color.argb(75,30,30,30)));

        recordVideoButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                try {
                    startRecordingVideo();
                } catch (Exception e) {
                    failCapture("Could not start video recording.", e);
                }
            }
        });

        recordAudioButton = new FloatingActionButton(this);
        recordAudioButton.setAlpha(0.66f);
        recordAudioButton.setSize(1);
        recordAudioButton.setId(video_record_audio_btn);
        recordAudioButton.setImageResource(ic_mic_black_24dp);
        recordAudioButton.setBackgroundTintList(ColorStateList.valueOf(Color.argb(75,30,30,30)));

        recordAudioButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                isAudioMuted = !isAudioMuted;
                if (isAudioMuted) {
                    recordAudioButton.setImageResource(ic_mic_off_white_24dp);
                }
                else{
                    recordAudioButton.setImageResource(ic_mic_black_24dp);
                }
                setMicMuted(isAudioMuted);
            }
        });

        pauseRecordingButton = new FloatingActionButton(this);
        pauseRecordingButton.setAlpha(0.66f);
        pauseRecordingButton.setSize(1);
        pauseRecordingButton.setId(video_pause_btn);
        pauseRecordingButton.setBackgroundTintList(ColorStateList.valueOf(Color.argb(75,30,30,30)));
        pauseRecordingButton.setImageResource(ic_pause_black_24dp);
        pauseRecordingButton.hide();

        pauseRecordingButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (isRecordingPaused){
                    resumeRecordingVideo();
                } else {
                    pauseRecordingVideo();
                }
            }
        });

        stopRecordingButton = new FloatingActionButton(this);
        stopRecordingButton.setAlpha(0.66f);
        stopRecordingButton.setSize(1);
        stopRecordingButton.setId(video_stop_btn);
        stopRecordingButton.setBackgroundTintList(ColorStateList.valueOf(Color.argb(75,30,30,30)));
        stopRecordingButton.setImageResource(ic_stop_black_24dp);
        stopRecordingButton.hide();

        stopRecordingButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                stopRecordingVideo();
            }
        });
        
        for (FloatingActionButton button : new FloatingActionButton[] {
                cancelButton, recordVideoButton, pauseRecordingButton, stopRecordingButton, recordAudioButton
        }) {
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            params.setMarginStart(dp(8));
            params.setMarginEnd(dp(8));
            buttonContainer.addView(button, params);
        }


        recordLengthTextView = new TextView(this);
        recordLengthTextView.setTextColor(Color.WHITE);
        recordLengthTextView.setTextSize(20);
        recordLengthTextView.setText("00:00/"+ secondsToString(videoMaxLengthInSeconds));

        RelativeLayout.LayoutParams  textParams= new RelativeLayout.LayoutParams(RelativeLayout.LayoutParams.WRAP_CONTENT, RelativeLayout.LayoutParams.WRAP_CONTENT);
        textParams.bottomMargin = dp(16);
        recordLengthTextView.setLayoutParams(textParams);
       
        controlPanel.addView(recordLengthTextView);
        controlPanel.addView(buttonContainer);
        relLayout.addView(controlPanel);

        ViewCompat.setOnApplyWindowInsetsListener(relLayout, (view, windowInsets) -> {
            Insets safe = windowInsets.getInsets(
                    WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.displayCutout());
            Insets controlInsets = Insets.max(
                    windowInsets.getInsetsIgnoringVisibility(
                            WindowInsetsCompat.Type.navigationBars() | WindowInsetsCompat.Type.displayCutout()),
                    windowInsets.getInsets(WindowInsetsCompat.Type.mandatorySystemGestures()));
            topButtonPanelParams.topMargin = safe.top + dp(16);
            topButtonPanelParams.leftMargin = safe.left + dp(16);
            topButtonPanel.setLayoutParams(topButtonPanelParams);
            controlPanelParams.leftMargin = controlInsets.left;
            controlPanelParams.rightMargin = controlInsets.right;
            controlPanelParams.bottomMargin = controlInsets.bottom + dp(24);
            controlPanel.setLayoutParams(controlPanelParams);
            controlPanel.setVisibility(View.VISIBLE);
            return windowInsets;
        });

        setContentView(relLayout);
        textureView.setSurfaceTextureListener(surfaceTextureListener);
        
    }

    private void turnFlashlight(boolean state)
    {
        if (previewBuilder == null || previewSession == null) {
            return;
        }
        try {
            if (state) {
                previewBuilder.set(CaptureRequest.FLASH_MODE, CaptureRequest.FLASH_MODE_TORCH);
            }
            else {
                previewBuilder.set(CaptureRequest.FLASH_MODE, CaptureRequest.FLASH_MODE_OFF);
            }
            previewSession.setRepeatingRequest(previewBuilder.build(), null, null);
        } catch (CameraAccessException e) {
            Log.e("MyCameraApp", e.toString());
        }
    }

    private void setMicMuted(boolean state){
        AudioManager myAudioManager = (AudioManager)getApplicationContext().getSystemService(Context.AUDIO_SERVICE);

        int workingAudioMode = myAudioManager.getMode();

        myAudioManager.setMode(AudioManager.MODE_IN_COMMUNICATION);
        myAudioManager.setMicrophoneMute(state);
        myAudioManager.setMode(workingAudioMode);
    }

    private void prepareMediaRecorder() throws IOException {
        recorder = new MediaRecorder();
        recorder.setVideoSource(MediaRecorder.VideoSource.SURFACE);
        recorder.setAudioSource(MediaRecorder.AudioSource.MIC);
        recorder.setOutputFormat(MPEG_4);

        lastRecordedFileUrl = getIntent().getStringExtra("NEXT_VIDEO_URL");
        recorder.setOutputFile(lastRecordedFileUrl);

        CamcorderProfile profile;
        if (viewSizeCalculator.selectedVideoSize.getHeight() >= 1080) {
            profile = CamcorderProfile.get(CamcorderProfile.QUALITY_1080P);
        } else if (viewSizeCalculator.selectedVideoSize.getHeight() == 720) {
            profile = CamcorderProfile.get(CamcorderProfile.QUALITY_720P);
        } else if (viewSizeCalculator.selectedVideoSize.getHeight() == 480) {
            profile = CamcorderProfile.get(CamcorderProfile.QUALITY_480P);
        } else {
            throw new IllegalStateException("No supported recording profile.");
        }
        recorder.setVideoFrameRate(profile.videoFrameRate);
        recorder.setVideoSize(profile.videoFrameWidth, profile.videoFrameHeight);
        recorder.setVideoEncodingBitRate(profile.videoBitRate);
        recorder.setVideoEncoder(MediaRecorder.VideoEncoder.H264);
        recorder.setAudioEncoder(MediaRecorder.AudioEncoder.AAC);
        recorder.setAudioEncodingBitRate(profile.audioBitRate);
        recorder.setAudioSamplingRate(profile.audioSampleRate);
        recordingRotation = getDisplayRotation();
        recorder.setOrientationHint((sensorOrientation - recordingRotation * 90 + 360) % 360);
        recorder.prepare();
    }


    private void cancelActivity() {
        failCapture("Video capture was cancelled.", null);
    }

    private void setRecordButtonReady(boolean ready) {
        recordVideoButton.setEnabled(ready);
        recordVideoButton.setAlpha(ready ? 0.66f : 0.33f);
    }

    private void startRecordingVideo() throws IOException, CameraAccessException {
        if (recorder != null || previewSession == null) {
            return;
        }

        if (null == cameraDevice || !textureView.isAvailable() || null == previewsize) {
            return;
        }
        final CameraDevice camera = cameraDevice;
        setRecordButtonReady(false);
        closePreviewSession();
        prepareMediaRecorder();
        SurfaceTexture texture = textureView.getSurfaceTexture();
        assert texture != null;
        texture.setDefaultBufferSize(previewsize.getWidth(), previewsize.getHeight());
        previewBuilder = camera.createCaptureRequest(CameraDevice.TEMPLATE_RECORD);
        List<Surface> surfaces = new ArrayList<>();

        Surface previewSurface = new Surface(texture);
        surfaces.add(previewSurface);
        previewBuilder.addTarget(previewSurface);
        Surface recorderSurface = recorder.getSurface();
        surfaces.add(recorderSurface);
        previewBuilder.addTarget(recorderSurface);

        if (isFlashLightOn) {
            previewBuilder.set(CaptureRequest.FLASH_MODE, CaptureRequest.FLASH_MODE_TORCH);
        }

        camera.createCaptureSession(surfaces, new CameraCaptureSession.StateCallback() {
            @Override
            public void onConfigured(CameraCaptureSession cameraCaptureSession) {
                if (camera != cameraDevice || isFinishing()) {
                    cameraCaptureSession.close();
                    return;
                }
                previewSession = cameraCaptureSession;
                if (getDisplayRotation() != recordingRotation) {
                    failCapture("The display rotated before recording started. Please try again.", null);
                    return;
                }
                try {
                    updatePreview();
                    recorder.start();
                    recordingResumedAt = SystemClock.elapsedRealtime();
                    isRecordingVideo = true;
                    recordVideoButton.hide();
                    cancelButton.hide();
                    stopRecordingButton.show();
                    pauseRecordingButton.show();
                    cameraHandler.postDelayed(recordingTick, 1000);
                } catch (CameraAccessException | RuntimeException e) {
                    failCapture("Could not start video recording.", e);
                }
            }

            @Override
            public void onConfigureFailed(CameraCaptureSession cameraCaptureSession) {
                cameraCaptureSession.close();
                if (camera == cameraDevice && !isFinishing()) {
                    failCapture("Could not configure video recording.", null);
                }
            }
        }, cameraHandler);
    }


    private void closePreviewSession() {
        if (previewSession != null) {
            previewSession.close();
            previewSession = null;
        }
    }


    private final Runnable recordingTick = new Runnable() {
        @Override
        public void run() {
            if (!isRecordingVideo || isRecordingPaused) {
                return;
            }
            long elapsed = recordedMillis + SystemClock.elapsedRealtime() - recordingResumedAt;
            int secondsElapsed = (int) (elapsed / 1000);
            recordLengthTextView.setText(secondsToString(secondsElapsed) + "/" + secondsToString(videoMaxLengthInSeconds));
            if (secondsElapsed >= videoMaxLengthInSeconds) {
                stopRecordingVideo();
                return;
            }
            cameraHandler.postDelayed(this, 1000 - elapsed % 1000);
        }
    };


    private String secondsToString(int seconds) {
        return String.format("%02d:%02d", seconds / 60, seconds % 60);
    }


    private void hideSystemViews() {
        View decorView = getWindow().getDecorView();
        // Hide both the navigation bar and the status bar.
        // SYSTEM_UI_FLAG_FULLSCREEN is only available on Android 4.1 and higher, but as
        // a general rule, you should design your app to hide the status bar whenever you
        // hide the navigation bar.
        int uiOptions = View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                | View.SYSTEM_UI_FLAG_FULLSCREEN |  View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                | View.SYSTEM_UI_FLAG_IMMERSIVE;
        decorView.setSystemUiVisibility(uiOptions);
    }

    private void pauseRecordingVideo(){
        if (isRecordingPaused){
            return;
        }
        try{
            recorder.pause();
            recordedMillis += SystemClock.elapsedRealtime() - recordingResumedAt;
            isRecordingPaused = true;
            cameraHandler.removeCallbacks(recordingTick);
            pauseRecordingButton.setImageResource(ic_radio_button_checked_black_24dp);
        }
        catch(Exception e){
            Log.e("MyCameraApp", e.getStackTrace().toString());
            e.printStackTrace();
        }
    }

    private void resumeRecordingVideo(){
        if (!isRecordingPaused){
            return;
        }

        try{
            recorder.resume();
            recordingResumedAt = SystemClock.elapsedRealtime();
            isRecordingPaused = false;
            pauseRecordingButton.setImageResource(ic_pause_black_24dp);
            cameraHandler.post(recordingTick);
        }
        catch(Exception e){
            Log.e("MyCameraApp", e.getStackTrace().toString());
            e.printStackTrace();
        }
    }

    private void stopRecordingVideo() {
        if (!isRecordingVideo) {
            return;
        }
        isRecordingVideo = false;
        cameraHandler.removeCallbacks(recordingTick);
        try {
            if (previewSession != null) {
                previewSession.stopRepeating();
                previewSession.abortCaptures();
            }
        } catch (CameraAccessException | IllegalStateException e) {
            Log.w("MyCameraApp", "Could not stop camera requests before finalizing the recording.", e);
        }

        try {
            recorder.stop();
        } catch (RuntimeException e) {
            failCapture("Recording ended before a playable video could be saved. Please try again.", e);
            return;
        }
        closeCamera();
        Intent intent = new Intent();
        intent.putExtra("video_url", lastRecordedFileUrl);
        setResult(RESULT_OK, intent);
        finish();
    }

    private void failCapture(String message, Exception cause) {
        if (cause != null) {
            Log.e("MyCameraApp", message, cause);
        }
        closeCamera();
        if (lastRecordedFileUrl != null) {
            File file = new File(lastRecordedFileUrl);
            if (file.exists() && !file.delete()) {
                Log.w("MyCameraApp", "Could not remove the incomplete recording.");
            }
        }
        Intent result = new Intent().putExtra(EXTRA_CAPTURE_ERROR, message);
        setResult(RESULT_CANCELED, result);
        finish();
    }

    private void updatePreview() throws CameraAccessException {
        setUpCaptureRequestBuilder(previewBuilder);
        previewSession.setRepeatingRequest(previewBuilder.build(), null, null);
    }

    private void setUpCaptureRequestBuilder(CaptureRequest.Builder builder) {
        builder.set(CaptureRequest.CONTROL_MODE, CameraMetadata.CONTROL_MODE_AUTO);
    }

    private void openCamera(int width, int height) {
        if (!resumed || isFinishing() || cameraOpening || cameraDevice != null) {
            return;
        }
        try {
            CameraManager manager = (CameraManager) getSystemService(Context.CAMERA_SERVICE);
            String[] cameraIds = manager.getCameraIdList();
            if (cameraIds.length == 0) {
                failCapture("No camera is available for video recording.", null);
                return;
            }

            String cameraId = cameraIds[0];
            CameraCharacteristics characteristics = manager.getCameraCharacteristics(cameraId);
            StreamConfigurationMap map = characteristics.get(CameraCharacteristics.SCALER_STREAM_CONFIGURATION_MAP);
            Integer orientation = characteristics.get(CameraCharacteristics.SENSOR_ORIENTATION);
            if (map == null || orientation == null) {
                failCapture("The camera does not report video preview capabilities.", null);
                return;
            }
            sensorOrientation = orientation;
            viewSizeCalculator.chooseVideoSize(map.getOutputSizes(MediaRecorder.class));
            int previewOrientation = isPreviewTransposed(getDisplayRotation())
                    ? Configuration.ORIENTATION_PORTRAIT : Configuration.ORIENTATION_LANDSCAPE;
            previewsize = viewSizeCalculator.chooseOptimalSize(map.getOutputSizes(SurfaceTexture.class),
                    width, height, previewOrientation);
            updatePreviewGeometry();
            cameraOpening = true;
            final int generation = ++cameraGeneration;
            manager.openCamera(cameraId, new CameraDevice.StateCallback() {
                @Override
                public void onOpened(CameraDevice camera) {
                    if (generation != cameraGeneration || isFinishing()) {
                        camera.close();
                        return;
                    }
                    cameraOpening = false;
                    cameraDevice = camera;
                    startCamera();
                }

                @Override
                public void onDisconnected(CameraDevice camera) {
                    handleCameraLoss(camera, generation, "The camera disconnected during video capture.");
                }

                @Override
                public void onError(CameraDevice camera, int error) {
                    handleCameraLoss(camera, generation, "The camera failed during video capture (error " + error + ").");
                }
            }, cameraHandler);
        } catch (CameraAccessException | RuntimeException e) {
            failCapture("Could not open the camera for video recording.", e);
        }
    }

    private int getDisplayRotation() {
        return getWindowManager().getDefaultDisplay().getRotation();
    }

    private boolean isPreviewTransposed(int rotation) {
        return (sensorOrientation - rotation * 90) % 180 != 0;
    }

    private void updatePreviewGeometry() {
        if (previewsize == null) {
            return;
        }
        int rotation = getDisplayRotation();
        boolean transposed = isPreviewTransposed(rotation);
        int width = transposed ? previewsize.getHeight() : previewsize.getWidth();
        int height = transposed ? previewsize.getWidth() : previewsize.getHeight();
        textureView.setAspectRatio(width, height);

        int viewWidth = textureView.getWidth();
        int viewHeight = textureView.getHeight();
        if (viewWidth == 0 || viewHeight == 0) {
            return;
        }
        float scale = Math.min((float) viewWidth / width, (float) viewHeight / height);
        boolean quarterTurn = rotation == Surface.ROTATION_90 || rotation == Surface.ROTATION_270;
        float centerX = viewWidth / 2f;
        float centerY = viewHeight / 2f;
        Matrix matrix = new Matrix();
        // TextureView accounts for the sensor orientation, but not display rotation.
        matrix.setScale((quarterTurn ? height : width) * scale / viewWidth,
                (quarterTurn ? width : height) * scale / viewHeight, centerX, centerY);
        matrix.postRotate(-rotation * 90f, centerX, centerY);
        textureView.setTransform(matrix);
    }

    private void onDisplayGeometryChanged() {
        if (isFinishing()) {
            return;
        }
        if (isRecordingVideo && getDisplayRotation() != recordingRotation) {
            // A single MP4 orientation hint cannot describe a rotation within a clip.
            stopRecordingVideo();
        } else {
            updatePreviewGeometry();
        }
    }

    private final DisplayManager.DisplayListener displayListener = new DisplayManager.DisplayListener() {
        @Override
        public void onDisplayAdded(int displayId) {}

        @Override
        public void onDisplayRemoved(int displayId) {}

        @Override
        public void onDisplayChanged(int displayId) {
            Display display = textureView.getDisplay();
            if (display != null && display.getDisplayId() == displayId) {
                onDisplayGeometryChanged();
            }
        }
    };

    @Override
    public void onConfigurationChanged(Configuration newConfig) {
        super.onConfigurationChanged(newConfig);
        onDisplayGeometryChanged();
    }

    private final TextureView.SurfaceTextureListener surfaceTextureListener = new TextureView.SurfaceTextureListener() {
        @Override
        public void onSurfaceTextureAvailable(SurfaceTexture surface, int width, int height) {
            openCamera(width, height);
        }

        @Override
        public void onSurfaceTextureSizeChanged(SurfaceTexture surface, int width, int height) {
            onDisplayGeometryChanged();
        }

        @Override
        public boolean onSurfaceTextureDestroyed(SurfaceTexture surface) {

            finishRecordingOrCloseCamera();
            return true;
        }

        @Override
        public void onSurfaceTextureUpdated(SurfaceTexture surface) {
        }
    };

    private void handleCameraLoss(CameraDevice camera, int generation, String message) {
        if (camera != cameraDevice) {
            camera.close();
        }
        if (generation == cameraGeneration && !isFinishing()) {
            failCapture(message, null);
        }
    }

    private void closeCamera() {
        cameraGeneration++;
        cameraOpening = false;
        isRecordingVideo = false;
        setRecordButtonReady(false);
        cameraHandler.removeCallbacks(recordingTick);
        closePreviewSession();
        previewBuilder = null;
        if (cameraDevice != null) {
            cameraDevice.close();
            cameraDevice = null;
        }
        if (recorder != null) {
            recorder.release();
            recorder = null;
        }
        if (isAudioMuted) {
            setMicMuted(false);
            isAudioMuted = false;
            recordAudioButton.setImageResource(ic_mic_black_24dp);
        }
        isFlashLightOn = false;
        flashLightButton.setImageResource(ic_flash_off_black_24dp);
    }

    private void finishRecordingOrCloseCamera() {
        if (isRecordingVideo) {
            stopRecordingVideo();
        } else if (recorder != null) {
            failCapture("Video capture was interrupted before recording started. Please try again.", null);
        } else {
            closeCamera();
        }
    }

    @Override
    protected void onPause() {
        resumed = false;
        displayManager.unregisterDisplayListener(displayListener);
        finishRecordingOrCloseCamera();
        super.onPause();
    }


    @Override
    public void onResume() {
        super.onResume();
        resumed = true;
        displayManager.registerDisplayListener(displayListener, cameraHandler);
        if (textureView.isAvailable()) {
            openCamera(textureView.getWidth(), textureView.getHeight());
        }
        hideSystemViews();
    }

    @Override
    public void onBackPressed() {
        cancelActivity();
    }

    private void startCamera() {

        if (null == cameraDevice || !textureView.isAvailable() || null == previewsize) {
            return;
        }
        final CameraDevice camera = cameraDevice;
        try {
            closePreviewSession();
            SurfaceTexture texture = textureView.getSurfaceTexture();
            assert texture != null;
            texture.setDefaultBufferSize(previewsize.getWidth(), previewsize.getHeight());
            previewBuilder = cameraDevice.createCaptureRequest(CameraDevice.TEMPLATE_PREVIEW);
            Surface previewSurface = new Surface(texture);
            previewBuilder.addTarget(previewSurface);
            camera.createCaptureSession(Collections.singletonList(previewSurface),
                    new CameraCaptureSession.StateCallback() {
                        @Override
                        public void onConfigured(CameraCaptureSession session) {
                            if (camera != cameraDevice || isFinishing()) {
                                session.close();
                                return;
                            }
                            previewSession = session;
                            try {
                                updatePreview();
                                setRecordButtonReady(true);
                            } catch (CameraAccessException | RuntimeException e) {
                                failCapture("Could not start the camera preview.", e);
                            }
                        }

                        @Override
                        public void onConfigureFailed(CameraCaptureSession session) {
                            session.close();
                            if (camera == cameraDevice && !isFinishing()) {
                                failCapture("Could not configure the camera preview.", null);
                            }
                        }
                    }, cameraHandler);
        } catch (CameraAccessException | RuntimeException e) {
            failCapture("Could not start the camera preview.", e);
        }
    }

}