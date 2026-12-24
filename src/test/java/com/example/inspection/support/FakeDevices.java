package com.example.inspection.support;

import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.List;

import javax.imageio.ImageIO;

import org.springframework.context.annotation.Primary;
import org.springframework.stereotype.Component;

import com.example.inspection.measurement.BrakeBench;
import com.example.inspection.measurement.BrakeVerdict;
import com.example.inspection.measurement.DamageDetector;
import com.example.inspection.measurement.DamageFinding;
import com.example.inspection.measurement.DeviceUnavailableException;

/** Stands in for the bench and the damage detector in API tests; tests choose the next answer. */
@Component
@Primary
public class FakeDevices implements BrakeBench, DamageDetector {

    public static final byte[] JPEG = jpeg();

    private volatile BrakeVerdict verdict;
    private volatile boolean offline;

    public FakeDevices() {
        reset();
    }

    public void reset() {
        verdict = BrakeVerdict.PASS;
        offline = false;
    }

    public void nextVerdict(BrakeVerdict verdict) {
        this.verdict = verdict;
    }

    public void goOffline() {
        this.offline = true;
    }

    @Override
    public List<Scenario> scenarios() {
        requireOnline();
        return List.of(new Scenario(0, "healthy", "Healthy brakes"));
    }

    @Override
    public Reading run(int scenario) {
        requireOnline();
        return new Reading("fake", verdict, 3000.5, 1800.0, 40.0,
                verdict == BrakeVerdict.PASS ? List.of() : List.of("IMBALANCE", "OVALITY"),
                new Curve(50, new double[] {0, 1500, 3000.5, 0}, new double[] {0, 900, 1800, 0}));
    }

    @Override
    public Analysis analyse(byte[] photo) {
        requireOnline();
        return new Analysis(List.of(new DamageFinding("dent", 0.8), new DamageFinding("scratch", 0.4)), JPEG);
    }

    /** A real one: the PDF report has to read it. */
    private static byte[] jpeg() {
        try (ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            ImageIO.write(new BufferedImage(40, 30, BufferedImage.TYPE_INT_RGB), "jpg", out);
            return out.toByteArray();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private void requireOnline() {
        if (offline) {
            throw new DeviceUnavailableException("The device is not available", null);
        }
    }
}
