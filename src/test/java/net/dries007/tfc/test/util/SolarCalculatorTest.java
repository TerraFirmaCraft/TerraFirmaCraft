/*
 * Licensed under the EUPL, Version 1.2.
 * You may obtain a copy of the Licence at:
 * https://joinup.ec.europa.eu/collection/eupl/eupl-text-eupl-12
 */

package net.dries007.tfc.test.util;

import net.minecraft.util.Mth;
import org.junit.jupiter.api.Test;

import net.dries007.tfc.client.overworld.SolarCalculator;
import net.dries007.tfc.data.providers.BuiltinWorldPreset;

import static net.dries007.tfc.test.TestAssertions.*;

public class SolarCalculatorTest
{
    final float DEFAULT_SCALE = BuiltinWorldPreset.defaultSettings().temperatureScale();

    @Test
    public void testLatitude()
    {
        assertEquals(-Mth.HALF_PI, SolarCalculator.getLatitude(-50_000, DEFAULT_SCALE)); // South Pole
        assertEquals(-Mth.PI / 4f, SolarCalculator.getLatitude(-40_000, DEFAULT_SCALE)); // South, Temperate
        assertEquals(-0, SolarCalculator.getLatitude(-30_000, DEFAULT_SCALE)); // Equator
        assertEquals(Mth.PI / 4f, SolarCalculator.getLatitude(-20_000, DEFAULT_SCALE)); // North, Temperate
        assertEquals(Mth.HALF_PI, SolarCalculator.getLatitude(-10_000, DEFAULT_SCALE)); // North Pole
        assertEquals(Mth.PI / 4f, SolarCalculator.getLatitude(0, DEFAULT_SCALE)); // North, Temperate
        assertEquals(0, SolarCalculator.getLatitude(10_000, DEFAULT_SCALE)); // Equator
        assertEquals(-Mth.PI / 4f, SolarCalculator.getLatitude(20_000, DEFAULT_SCALE)); // South, Temperate
        assertEquals(-Mth.HALF_PI, SolarCalculator.getLatitude(30_000, DEFAULT_SCALE)); // South Pole
        assertEquals(-Mth.PI / 4f, SolarCalculator.getLatitude(40_000, DEFAULT_SCALE)); // South, Temperate
        assertEquals(0, SolarCalculator.getLatitude(50_000, DEFAULT_SCALE)); // Equator
    }

    @Test
    public void testDeclinationAtPoleAtSolsticeIsConstant()
    {
        final var pos = SolarCalculator.getSunPosition(-10_000, DEFAULT_SCALE, 0f, 0f);
        for (int h = 0; h < 24; h++)
            assertEquals(pos.zenith(), SolarCalculator.getSunPosition(-10_000, DEFAULT_SCALE, 0f, h / 24f).zenith(), 0.000001);
    }

    @Test
    public void testSunIsAlwaysVisibleAtNoonAtEquator()
    {
        for (int d = 0; d < 72; d++)
            assertTrue(SolarCalculator.getSunPosition(10_000, DEFAULT_SCALE, d / 72f, 0.5f).zenith() < Mth.HALF_PI);
    }

    @Test
    public void testSunIsNeverVisibleAtMidnightAtNorthHemisphereTemperate()
    {
        for (int d = 0; d < 72; d++)
            assertTrue(SolarCalculator.getSunPosition(0, DEFAULT_SCALE, d / 72f, 0f).zenith() > Mth.HALF_PI);
    }

    @Test
    public void testSunBasedDayTimeNoonAndMidnightAreConstantAroundEquator()
    {
        for (int d = 0; d < 72; d++)
        {
            // Assert that midnight, noon correspond daytime to the correct sun position at the equator all days of the year
            assertEquals(18_000, SolarCalculator.getSunBasedDayTime(10_000, DEFAULT_SCALE, d / 72f, 0));
            assertEquals(6_000, SolarCalculator.getSunBasedDayTime(10_000, DEFAULT_SCALE, d / 72f, 0.5f));

            // Same with temperate regions
            assertEquals(18_000, SolarCalculator.getSunBasedDayTime(0, DEFAULT_SCALE, d / 72f, 0));
            assertEquals(6_000, SolarCalculator.getSunBasedDayTime(0, DEFAULT_SCALE, d / 72f, 0.5f));
        }
    }

    // Fraction of year where the declination term sin(2pi * (284/365 + foy)) is (approximately) zero
    final float EQUINOX = 1f - 284f / 365f;

    private static double[] sunDirection(net.dries007.tfc.client.overworld.SkyPos pos)
    {
        // Mirrors LevelRendererExtension.rotateTo: Ry(azimuth) * Rx(-zenith) applied to (0, 1, 0)
        final double zenith = pos.zenith();
        final double azimuth = pos.azimuth();
        return new double[] {
            -Math.sin(zenith) * Math.sin(azimuth),
            Math.cos(zenith),
            -Math.sin(zenith) * Math.cos(azimuth)
        };
    }

    private static double angleBetweenDegrees(double[] a, double[] b)
    {
        final double dot = Mth.clamp(a[0] * b[0] + a[1] * b[1] + a[2] * b[2], -1, 1);
        return Math.toDegrees(Math.acos(dot));
    }

    private static double wrappedAzimuthDifferenceDegrees(double from, double to)
    {
        return ((Math.toDegrees(to - from) + 180) % 360 + 360) % 360 - 180;
    }

    @Test
    public void testSunPositionIsFiniteAtZenithSingularity()
    {
        // At the equator on an equinox, the sun is exactly overhead at noon (zenith = 0), where azimuth is undefined.
        // The position must still be finite (previously the azimuth formula divided by sin(zenith) = 0, giving NaN).
        final var pos = SolarCalculator.getSunPosition(10_000, DEFAULT_SCALE, EQUINOX, 0.5f);
        assertTrue(Float.isFinite(pos.zenith()));
        assertTrue(Float.isFinite(pos.azimuth()));
        assertTrue(pos.zenith() < 0.01f);
        assertTrue(sunDirection(pos)[1] > 0.9999);
    }

    @Test
    public void testSunDirectionIsContinuousAcrossNoonAtEquator()
    {
        // Sweeping time through noon at the equator, and sweeping latitude through the subsolar point at noon
        // (walking north-south underneath the sun), the sun direction must move continuously with no jumps.
        double[] previous = null;
        for (int i = 0; i <= 400; i++)
        {
            final var pos = SolarCalculator.getSunPosition(10_000, DEFAULT_SCALE, EQUINOX, 0.4f + i * 0.0005f);
            assertTrue(Float.isFinite(pos.azimuth()));
            final double[] direction = sunDirection(pos);
            if (previous != null)
                assertTrue(angleBetweenDegrees(previous, direction) < 1.0);
            previous = direction;
        }

        previous = null;
        for (int z = 9_900; z <= 10_100; z++)
        {
            final var pos = SolarCalculator.getSunPosition(z, DEFAULT_SCALE, EQUINOX, 0.5f);
            assertTrue(Float.isFinite(pos.azimuth()));
            final double[] direction = sunDirection(pos);
            if (previous != null)
                assertTrue(angleBetweenDegrees(previous, direction) < 1.0);
            previous = direction;
        }
    }

    @Test
    public void testPoleAzimuthRotatesWithHourAngle()
    {
        // At the north pole, cos(latitude) = 0, so the previous azimuth formula divided by zero all day.
        // In midsummer the sun circles the pole once per day, so azimuth must rotate steadily with the hour angle.
        final float solstice = 1.25f - 284f / 365f;
        double previousAzimuth = SolarCalculator.getSunPosition(-10_000, DEFAULT_SCALE, solstice, 0f).azimuth();
        assertTrue(Float.isFinite((float) previousAzimuth));
        for (float fractionOfDay : new float[] {0.25f, 0.5f, 0.75f, 1f})
        {
            final double azimuth = SolarCalculator.getSunPosition(-10_000, DEFAULT_SCALE, solstice, fractionOfDay).azimuth();
            assertTrue(Float.isFinite((float) azimuth));
            assertEquals(-90.0, wrappedAzimuthDifferenceDegrees(previousAzimuth, azimuth), 2.0);
            previousAzimuth = azimuth;
        }
    }

    @Test
    public void testKnownAzimuthValues()
    {
        // Equator, equinox: sunrise in the east, sunset in the west (azimuth convention of getSunPosition)
        assertEquals(3 * Mth.HALF_PI, SolarCalculator.getSunPosition(10_000, DEFAULT_SCALE, EQUINOX, 0.25f).azimuth(), 0.02);
        assertEquals(Mth.HALF_PI, SolarCalculator.getSunPosition(10_000, DEFAULT_SCALE, EQUINOX, 0.75f).azimuth(), 0.02);

        // Northern temperate (z = 0, latitude +45 degrees), equinox noon: sun due south at zenith 45 degrees
        final var pos = SolarCalculator.getSunPosition(0, DEFAULT_SCALE, EQUINOX, 0.5f);
        assertEquals(Mth.PI, pos.azimuth(), 0.02);
        assertEquals(Mth.PI / 4f, pos.zenith(), 0.02);
    }

    @Test
    public void testSunBasedDayTimeNoonAndMidnightAreEndlessAroundPoles()
    {
        for (int h = 0; h < 24; h++)
        {
            // At the poles at peak seasons, day time should always be night/day
            final int northPoleWinter = SolarCalculator.getSunBasedDayTime(-10_000, DEFAULT_SCALE, 0f, h / 24f);
            final int northPoleSummer = SolarCalculator.getSunBasedDayTime(-10_000, DEFAULT_SCALE, 0.5f, h / 24f);

            assertTrue(northPoleWinter > 12_000);
            assertTrue(northPoleSummer < 12_000);
        }
    }
}
