package com.example.animatedscreen_denislopezsacher;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.AnimatorSet;
import android.animation.ObjectAnimator;
import android.animation.ValueAnimator;
import android.graphics.drawable.Animatable;
import android.graphics.drawable.AnimationDrawable;
import android.graphics.drawable.Drawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.view.animation.LinearInterpolator;
import android.widget.ImageView;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

public class MainActivity extends AppCompatActivity {

    private static final long LAUNCH_DURATION_MS = 8000;

    private final Handler mainHandler = new Handler(Looper.getMainLooper());

    private AnimatorSet launchAnim;
    private AnimationDrawable thrustAnimation;
    private ValueAnimator flamePulse;
    private ValueAnimator cloudsAnim;

    private View root;
    private View rocketContainer;
    private ImageView rocketImage;
    private ImageView flameImage;
    private ImageView cloudsImage;
    private ImageView backgroundImage;

    private boolean isLooping = false;

    private float startOffsetY = 0f;
    private float travelY = 0f;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_main);

        root = findViewById(R.id.main);

        ViewCompat.setOnApplyWindowInsetsListener(root, (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        rocketContainer = findViewById(R.id.rocketContainer);
        rocketImage = findViewById(R.id.rocket_image);
        flameImage = findViewById(R.id.flameImage);
        cloudsImage = findViewById(R.id.cloudsImage);
        backgroundImage = findViewById(R.id.backgroundImage);

        flameImage.setBackgroundResource(R.drawable.rocket_thrust);
        Drawable bg = flameImage.getBackground();
        if (bg instanceof AnimationDrawable) {
            thrustAnimation = (AnimationDrawable) bg;
        }

        rocketImage.setOnClickListener(v -> startThrust());

        ImageView vectorIcon = findViewById(R.id.vectorIcon);
        Drawable icon = vectorIcon.getDrawable();
        if (icon instanceof Animatable) {
            ((Animatable) icon).start();
        }

        // Estado inicial: empieza ligeramente fuera de pantalla (abajo) para garantizar que se vea reaparecer
        root.post(() -> {
            computeTravel();
            placeRocketAtStart();
        });
    }

    @Override
    protected void onStart() {
        super.onStart();
        isLooping = true;
        rocketContainer.post(this::startLaunchLoop);
    }

    @Override
    protected void onStop() {
        isLooping = false;
        stopAll();
        super.onStop();
    }

    private void startThrust() {
        if (thrustAnimation != null) {
            thrustAnimation.stop();
            thrustAnimation.start();
        }

        if (flamePulse != null) flamePulse.cancel();
        flamePulse = ValueAnimator.ofFloat(0f, 1f);
        flamePulse.setDuration(140);
        flamePulse.setRepeatCount(ValueAnimator.INFINITE);
        flamePulse.setRepeatMode(ValueAnimator.REVERSE);
        flamePulse.setInterpolator(new LinearInterpolator());
        flamePulse.addUpdateListener(a -> {
            float t = (float) a.getAnimatedValue();
            flameImage.setAlpha(0.55f + 0.35f * t);
            flameImage.setScaleY(0.92f + 0.12f * t);
            flameImage.setScaleX(0.96f + 0.06f * t);
        });
        flamePulse.start();
    }

    private void startLaunchLoop() {
        if (!isLooping) return;
        if (launchAnim != null && launchAnim.isRunning()) return;

        computeTravel();

        // Coloca SIEMPRE el cohete en la base antes de iniciar el ascenso
        placeRocketAtStart();
        startThrust();

        int rootH = root.getHeight();
        if (rootH <= 0) {
            root.post(this::startLaunchLoop);
            return;
        }

        // Prepara animación de nubes sincronizada con el ascenso (paralaje)
        if (cloudsAnim != null) {
            cloudsAnim.cancel();
            cloudsAnim = null;
        }
        float cloudsTravel = rootH * 0.6f; // paralaje suave
        cloudsAnim = ValueAnimator.ofFloat(0f, cloudsTravel);
        cloudsAnim.setDuration(LAUNCH_DURATION_MS);
        cloudsAnim.setInterpolator(new LinearInterpolator());
        cloudsAnim.addUpdateListener(a -> cloudsImage.setTranslationY((Float) a.getAnimatedValue()));
        cloudsAnim.addListener(new AnimatorListenerAdapter() {
            @Override
            public void onAnimationEnd(Animator animation) {
                cloudsAnim = null;
            }

            @Override
            public void onAnimationCancel(Animator animation) {
                cloudsAnim = null;
            }
        });

        ObjectAnimator rocketUp = ObjectAnimator.ofFloat(rocketContainer, View.TRANSLATION_Y, startOffsetY, travelY);
        rocketUp.setDuration(LAUNCH_DURATION_MS);
        rocketUp.setInterpolator(new LinearInterpolator());

        ValueAnimator darkenAnimator = ValueAnimator.ofFloat(0f, 1f);
        darkenAnimator.setDuration(LAUNCH_DURATION_MS);
        darkenAnimator.setInterpolator(new LinearInterpolator());
        darkenAnimator.addUpdateListener(a -> {
            float t = (float) a.getAnimatedValue();
            backgroundImage.setAlpha(1f);
            cloudsImage.setAlpha(0.85f * (1f - 0.9f * t));
        });

        launchAnim = new AnimatorSet();
        launchAnim.playTogether(rocketUp, darkenAnimator, cloudsAnim);
        launchAnim.addListener(new AnimatorListenerAdapter() {
            @Override
            public void onAnimationEnd(Animator animation) {
                if (animation != launchAnim) return;
                launchAnim = null;
                if (!isLooping || isFinishing() || isDestroyed()) return;

                // Reinicio secuencial sencillo: reset en la base, pausa visible y siguiente ciclo
                mainHandler.postDelayed(() -> {
                    if (!isLooping) return;

                    placeRocketAtStart(); // base visible

                    mainHandler.postDelayed(() -> {
                        if (isLooping) startLaunchLoop();
                    }, 1500); // 1.5s de pausa visible
                }, 300); // pequeño respiro tras el ascenso
            }

            @Override
            public void onAnimationCancel(Animator animation) {
                if (cloudsAnim != null) {
                    cloudsAnim.cancel();
                    cloudsAnim = null;
                }
            }
        });

        cloudsAnim.start();
        launchAnim.start();
    }

    /**
     * Calcula offsets de inicio y fin usando el área visible real.
     */
    private void computeTravel() {
        int rootH = root.getHeight();
        if (rootH <= 0) return;

        int visibleH = rootH - root.getPaddingTop() - root.getPaddingBottom();
        int rocketH = rocketContainer.getHeight();

        // El cohete empieza en su posición natural (translationY=0, anclado al bottom del parent)
        // y termina completamente fuera por arriba
        startOffsetY = 0f;
        travelY = -(visibleH + rocketH);
    }

    /**
     * Pone el cohete en su posición de inicio (abajo, en la base) garantizando que se vea.
     */
    private void placeRocketAtStart() {
        // CRÍTICO: cancela TODAS las animaciones pendientes antes de resetear
        rocketContainer.animate().cancel();
        cloudsImage.animate().cancel();

        // Fuerza que todas las animaciones se detengan inmediatamente
        rocketContainer.clearAnimation();
        cloudsImage.clearAnimation();

        // Resetea a la posición BASE (translationY = 0 = anclado al bottom por el constraint)
        rocketContainer.setTranslationY(0f);
        rocketContainer.setAlpha(1f);
        rocketContainer.setVisibility(View.VISIBLE);
        cloudsImage.setTranslationY(0f);
        cloudsImage.setAlpha(0.85f);
        backgroundImage.setAlpha(1f);

        flameImage.setAlpha(0.85f);
        flameImage.setScaleX(1f);
        flameImage.setScaleY(1f);

        // Fuerza actualización inmediata del layout
        rocketContainer.forceLayout();
        root.forceLayout();
    }


    /**
     * Stop total usado solo en onStop.
     */
    private void stopAll() {
        if (launchAnim != null) {
            launchAnim.cancel();
            launchAnim = null;
        }
        if (cloudsAnim != null) {
            cloudsAnim.cancel();
            cloudsAnim = null;
        }
        if (thrustAnimation != null) {
            thrustAnimation.stop();
        }
        if (flamePulse != null) {
            flamePulse.cancel();
            flamePulse = null;
        }
        rocketContainer.animate().cancel();
        cloudsImage.animate().cancel();
        mainHandler.removeCallbacksAndMessages(null);
    }
}