package com.oibsip.unitconverter;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.Arrays;

public class NavigationStructureTest {

    @Test
    public void hasExactlyTwoPrimarySections() {
        assertEquals(Arrays.asList("CONVERT", "TIME"), NavigationStructure.primarySections());
        assertTrue(NavigationStructure.isPrimarySection("CONVERT"));
        assertTrue(NavigationStructure.isPrimarySection("TIME"));
        assertFalse(NavigationStructure.isPrimarySection("MULTI"));
        assertFalse(NavigationStructure.isPrimarySection("CURRENCY"));
    }

    @Test
    public void eachPrimarySectionHasTwoSubsections() {
        assertEquals(Arrays.asList("Unit", "Currency"),
                NavigationStructure.subSections(NavigationStructure.CONVERT));
        assertEquals(Arrays.asList("Duration", "Time Zone"),
                NavigationStructure.subSections(NavigationStructure.TIME));
        assertTrue(NavigationStructure.subSections("UNKNOWN").isEmpty());
        assertTrue(NavigationStructure.subSections(null).isEmpty());
    }

    @Test
    public void destinationsAreOnlyTheTwoPrimaryHosts() {
        assertEquals("MultiConvertActivity",
                NavigationStructure.destinationFor(NavigationStructure.CONVERT));
        assertEquals("TimeActivity",
                NavigationStructure.destinationFor(NavigationStructure.TIME));
        assertNull(NavigationStructure.destinationFor("UNIT"));
        assertNull(NavigationStructure.destinationFor(null));
    }
}
