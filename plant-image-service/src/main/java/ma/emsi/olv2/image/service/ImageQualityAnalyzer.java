package ma.emsi.olv2.image.service;

import org.springframework.stereotype.Component;

import javax.imageio.ImageIO;
import java.awt.Color;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/**
 * Contrôle qualité déterministe et explicable des photos avant inférence IA :
 * 1. Résolution minimale (>= 224x224, format d'entrée ViT-Tiny).
 * 2. Netteté par variance du filtre Laplacien (détection du flou).
 * 3. Luminosité moyenne (détection sous-exposition / surexposition).
 */
@Component
public class ImageQualityAnalyzer {

    private static final int MIN_DIMENSION = 224;
    private static final double MIN_BLUR_VARIANCE = 25.0;
    private static final double MIN_BRIGHTNESS = 35.0;
    private static final double MAX_BRIGHTNESS = 235.0;

    public record QualityReport(
            int width,
            int height,
            double blurScore,
            double brightnessScore,
            double qualityScore,
            boolean imageInexploitable,
            String rejectionReason
    ) {}

    public QualityReport analyze(byte[] imageBytes) {
        BufferedImage img;
        try {
            img = ImageIO.read(new ByteArrayInputStream(imageBytes));
        } catch (IOException e) {
            throw new IllegalArgumentException("Impossible de décoder le fichier image.", e);
        }
        if (img == null) {
            throw new IllegalArgumentException("Le fichier fourni n'est pas une image valide (JPEG/PNG).");
        }

        int width = img.getWidth();
        int height = img.getHeight();

        // Échantillonnage rapide sur une grille max 256x256 pour calculer netteté + luminosité en < 10 ms
        int stepX = Math.max(1, width / 256);
        int stepY = Math.max(1, height / 256);
        int gw = width / stepX;
        int gh = height / stepY;
        double[][] gray = new double[gh][gw];

        double sumBrightness = 0.0;
        int count = 0;
        for (int y = 0; y < gh; y++) {
            for (int x = 0; x < gw; x++) {
                Color c = new Color(img.getRGB(x * stepX, y * stepY));
                double lum = 0.299 * c.getRed() + 0.587 * c.getGreen() + 0.114 * c.getBlue();
                gray[y][x] = lum;
                sumBrightness += lum;
                count++;
            }
        }
        double brightness = count > 0 ? sumBrightness / count : 0.0;

        // Variance du Laplacien (noyau 4-voisins : -4*centre + haut + bas + gauche + droite)
        double sumLap = 0.0;
        double sumLapSq = 0.0;
        int lapCount = 0;
        for (int y = 1; y < gh - 1; y++) {
            for (int x = 1; x < gw - 1; x++) {
                double lap = gray[y - 1][x] + gray[y + 1][x] + gray[y][x - 1] + gray[y][x + 1] - 4.0 * gray[y][x];
                sumLap += lap;
                sumLapSq += lap * lap;
                lapCount++;
            }
        }
        double blurVariance = 0.0;
        if (lapCount > 0) {
            double meanLap = sumLap / lapCount;
            blurVariance = (sumLapSq / lapCount) - (meanLap * meanLap);
        }

        List<String> issues = new ArrayList<>();
        if (width < MIN_DIMENSION || height < MIN_DIMENSION) {
            issues.add("Résolution trop faible (" + width + "x" + height + ", minimum 224x224)");
        }
        if (blurVariance < MIN_BLUR_VARIANCE) {
            issues.add(String.format("Image trop floue (netteté=%.1f < %.1f)", blurVariance, MIN_BLUR_VARIANCE));
        }
        if (brightness < MIN_BRIGHTNESS) {
            issues.add(String.format("Image sous-exposée (luminosité=%.1f < %.1f)", brightness, MIN_BRIGHTNESS));
        } else if (brightness > MAX_BRIGHTNESS) {
            issues.add(String.format("Image surexposée (luminosité=%.1f > %.1f)", brightness, MAX_BRIGHTNESS));
        }

        // Score global sur 100
        double resScore = (width >= MIN_DIMENSION && height >= MIN_DIMENSION) ? 100.0 : 40.0;
        double sharpScore = Math.min(100.0, (blurVariance / 200.0) * 100.0);
        double expoScore = (brightness >= MIN_BRIGHTNESS && brightness <= MAX_BRIGHTNESS)
                ? 100.0 - Math.min(40.0, Math.abs(brightness - 130.0) * 0.35)
                : 30.0;
        double qualityScore = Math.round((0.30 * resScore + 0.45 * sharpScore + 0.25 * expoScore) * 10.0) / 10.0;

        boolean inexploitable = !issues.isEmpty();
        String reason = inexploitable ? String.join(" ; ", issues) : null;

        return new QualityReport(
                width,
                height,
                Math.round(blurVariance * 10.0) / 10.0,
                Math.round(brightness * 10.0) / 10.0,
                qualityScore,
                inexploitable,
                reason
        );
    }
}
