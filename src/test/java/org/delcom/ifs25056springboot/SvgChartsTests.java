package org.delcom.ifs25056springboot;

import org.delcom.ifs25056springboot.adapter.presenter.SvgCharts;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SvgChartsTests {
    private final SvgCharts charts = new SvgCharts();

    @Test
    void donutAnglesTotalExactlyThreeHundredSixtyForOneAndManyMembers() {
        String one = charts.donut(List.of(slice("Solo", "10")));
        assertTrue(one.contains("data-angle=\"360\""));
        assertTrue(one.contains("<title>Distribusi porsi hak</title>"));
        assertTrue(one.contains("<desc>Persentase hak setiap anggota"));

        String many = charts.donut(List.of(slice("A", "60"), slice("B", "20"), slice("C", "20")));
        Matcher matcher = Pattern.compile("data-angle=\"([^\"]+)\"").matcher(many);
        BigDecimal total = BigDecimal.ZERO;
        int count = 0;
        while (matcher.find()) {
            total = total.add(new BigDecimal(matcher.group(1)));
            count++;
        }
        assertEquals(3, count);
        assertEquals(new BigDecimal("360"), total);
        assertTrue(many.contains("stroke=\"#0072B2\""));
        assertTrue(many.contains("stroke=\"#B86B00\""));
        assertTrue(many.contains("stroke=\"#007A5E\""));
    }

    @Test
    void donutDisplaysFriendlyZeroStateAndOmitsZeroSlices() {
        String empty = charts.donut(List.of(slice("A", "0")));
        assertTrue(empty.contains("Belum ada kontribusi terverifikasi"));
        assertTrue(empty.contains("fill=\"#808080\""));
        assertTrue(empty.contains("<desc>Belum ada kontribusi terverifikasi.</desc>"));

        String mixed = charts.donut(List.of(slice("Zero", "0"), slice("Positive", "100")));
        assertTrue(mixed.contains("Positive — 100.00%"));
        assertFalse(mixed.contains("Zero"));
    }

    @Test
    void escapesMemberNamesAndCyclesContrastingColorsAcrossManyMembers() {
        String unsafe = charts.donut(List.of(slice("<script>& \"Ayu's\"", "50"), slice("Bima", "50")));
        assertTrue(unsafe.contains("&lt;script&gt;&amp; &quot;Ayu&apos;s&quot;"));
        assertFalse(unsafe.contains("<script>"));

        List<SvgCharts.Slice> many = new ArrayList<>();
        for (int i = 0; i < 11; i++) {
            many.add(slice("M" + i, "1"));
        }
        String svg = charts.donut(many);
        assertTrue(svg.contains("viewBox=\"0 0 700 376\""));
        assertEquals(4, occurrences(svg, "#0072B2"));
    }

    @Test
    void horizontalBarsShowRupiahEscapeNamesAndHandleZeroValues() {
        String bar = charts.bar(List.of(new SvgCharts.BarItem("<A&B>", new BigDecimal("200.50")),
                new SvgCharts.BarItem("B", new BigDecimal("100.00"))));
        assertTrue(bar.contains("&lt;A&amp;B&gt;"));
        assertTrue(bar.contains("Rp"));
        assertTrue(bar.contains("<rect"));
        assertTrue(bar.contains("<desc>Nilai terbobot tiap anggota"));

        String zero = charts.bar(List.of(new SvgCharts.BarItem("Zero", BigDecimal.ZERO)));
        assertTrue(zero.contains("width=\"0\""));
        String empty = charts.bar(List.of());
        assertTrue(empty.contains("Belum ada kontribusi terverifikasi"));
        assertTrue(empty.contains("<desc>Belum ada kontribusi terverifikasi.</desc>"));
    }

    @Test
    void rejectsInvalidChartInputs() {
        assertThrows(IllegalArgumentException.class, () -> charts.donut(null));
        assertThrows(IllegalArgumentException.class, () -> charts.donut(Arrays.asList((SvgCharts.Slice) null)));
        assertThrows(IllegalArgumentException.class, () -> charts.donut(Arrays.asList(new SvgCharts.Slice(null,
                BigDecimal.ONE))));
        assertThrows(IllegalArgumentException.class, () -> charts.donut(Arrays.asList(new SvgCharts.Slice("A",
                null))));
        assertThrows(IllegalArgumentException.class,
                () -> charts.donut(List.of(slice("A", "-1"))));
        assertThrows(IllegalArgumentException.class, () -> charts.bar(null));
        assertThrows(IllegalArgumentException.class, () -> charts.bar(Arrays.asList((SvgCharts.BarItem) null)));
        assertThrows(IllegalArgumentException.class, () -> charts.bar(Arrays.asList(
                new SvgCharts.BarItem(null, BigDecimal.ONE))));
        assertThrows(IllegalArgumentException.class, () -> charts.bar(Arrays.asList(
                new SvgCharts.BarItem("A", null))));
        assertThrows(IllegalArgumentException.class, () -> charts.bar(List.of(
                new SvgCharts.BarItem("A", BigDecimal.ONE.negate()))));
    }

    private static SvgCharts.Slice slice(String name, String percent) {
        return new SvgCharts.Slice(name, new BigDecimal(percent));
    }

    private static int occurrences(String text, String value) {
        return (text.length() - text.replace(value, "").length()) / value.length();
    }
}
