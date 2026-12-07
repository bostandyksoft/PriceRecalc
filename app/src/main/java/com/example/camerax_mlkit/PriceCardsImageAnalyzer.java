package com.example.camerax_mlkit;

import static androidx.camera.core.ImageAnalysis.COORDINATE_SYSTEM_ORIGINAL;

import android.graphics.Matrix;
import android.graphics.Rect;
import android.media.Image;
import android.util.Size;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.camera.core.ImageAnalysis;
import androidx.camera.core.ImageProxy;
import androidx.camera.view.TransformExperimental;
import androidx.camera.view.transform.CoordinateTransform;
import androidx.camera.view.transform.ImageProxyTransformFactory;
import androidx.camera.view.transform.OutputTransform;
import androidx.core.util.Consumer;
import androidx.core.util.Supplier;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Executor;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ThreadPoolExecutor;

public class PriceCardsImageAnalyzer implements ImageAnalysis.Analyzer {

    private final int mTargetCoordinateSystem;
    private final Executor mExecutor;
    private final Consumer<List<Result>> mConsumer;
    @TransformExperimental
    private final ImageProxyTransformFactory mImageAnalysisTransformFactory;
    @Nullable
    private Matrix mSensorToTarget;
    private Long lastRequest;
    private boolean responded;
    private List<Result> lastResult;
    private ExecutorService executorService = Executors.newFixedThreadPool(5);

    @TransformExperimental
    public PriceCardsImageAnalyzer(int mTargetCoordinateSystem,
                                   @NonNull Executor executor,
                                   @NonNull Consumer<List<Result>> consumer) {
        this.mTargetCoordinateSystem = mTargetCoordinateSystem;
        this.mExecutor = executor;
        this.mConsumer = consumer;
        this.mImageAnalysisTransformFactory = new ImageProxyTransformFactory();
        this.mImageAnalysisTransformFactory.setUsingRotationDegrees(true);
    }

    @TransformExperimental
    @Override
    public void analyze(@NonNull ImageProxy imageProxy) {
        System.out.printf("%s %s %s", lastRequest, responded, System.nanoTime());
0        if (lastRequest == null || !responded || Duration.ofNanos(System.nanoTime() - lastRequest).getSeconds() > 1) {
            lastRequest = System.nanoTime();

            //TODO realize consumer
            Matrix transform = new Matrix();
            if (getTargetCoordinateSystem() != COORDINATE_SYSTEM_ORIGINAL) {
                // Calculate the transform if not COORDINATE_SYSTEM_ORIGINAL.
                Matrix sensorToTarget = mSensorToTarget;
                if (sensorToTarget == null) {
                    // If the app set a target coordinate system, do not perform detection until the
                    // transform is ready.
                    imageProxy.close();
                    return;
                }
                OutputTransform analysisTransform =
                        mImageAnalysisTransformFactory.getOutputTransform(imageProxy);
                Size cropRectSize = new Size(imageProxy.getCropRect().width(),
                        imageProxy.getCropRect().height());
                CoordinateTransform coordinateTransform = new CoordinateTransform(analysisTransform,
                        new OutputTransform(sensorToTarget, cropRectSize));
                coordinateTransform.transform(transform);
            }
            imageProxy.close();

            responded = false;
            loadPriceCards(imageProxy, (results) -> {
                responded = true;
                lastResult = new ArrayList<>(results);
                mExecutor.execute(() ->
                        mConsumer.accept(
                                lastResult
                        )
                );
            });
        } else {
            mExecutor.execute(() -> mConsumer.accept(lastResult));
        }
    }

    private void loadPriceCards(ImageProxy image, Consumer<List<Result>> results) {
        executorService.execute(new Runnable() {
            @Override
            public void run() {
                try {
                    System.out.println("Sleep");

                    Thread.sleep(5000);
                    int left = (int) (Math.random() * image.getWidth());
                    int top = (int) (Math.random() * image.getHeight());

                    results.accept(List.of(
                            new Result(
                                    new Rect(left, top, left + 100, top + 100),
                                    "Конфеты \"День рожденья Ильича\"",
                                    "р/кг",
                                    200.0,
                                    1.0
                            )
                    ));
                } catch (Exception e) {
                    System.out.printf("Error load image %s", e.getMessage());
                }
            }
        });
    }

    @Override
    public final void updateTransform(@Nullable Matrix matrix) {
        if (matrix == null) {
            mSensorToTarget = null;
        } else {
            mSensorToTarget = new Matrix(matrix);
        }
    }

    public static class Result {
        private final Rect boundingBox;
        private final String description;
        private final String meas;
        private final Double price;
        private final Double weight;

        public Result(Rect boundingBox, String description, String meas, Double price, Double weight) {
            this.boundingBox = boundingBox;
            this.description = description;
            this.meas = meas;
            this.price = price;
            this.weight = weight;
        }

        public Rect getBoundingBox() {
            return boundingBox;
        }

        public String getDescription() {
            return description;
        }

        public Double getPrice() {
            return price;
        }

        public Double getWeight() {
            return weight;
        }

        public String getMeas() {
            return meas;
        }
    }

}
