package fr.clementgre.pdf4teachers.ai;

import fr.clementgre.pdf4teachers.ai.CopyReadings.Entry;
import fr.clementgre.pdf4teachers.ai.GradingReport.Copy;
import fr.clementgre.pdf4teachers.ai.GradingReport.Marks;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Locale;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class GradingReportTest {

    private static Copy copy(boolean validated, double mark, double gradeA, double aiA){
        return new Copy(validated, mark, 10, Map.of("a", gradeA, "b", 2.0),
                Map.of("a", new Entry("", 0, 0, 0, "", aiA), "b", new Entry("", 0, 0, 0, "", Double.isNaN(aiA) ? aiA : 2)));
    }

    @Test
    void comparesTheValidatedCopiesWithTheAi(){
        Marks marks = GradingReport.marks(List.of(copy(true, 8, 1, 1), copy(true, 14, 3, 2), copy(true, 17, 1, Double.NaN), copy(false, 2, 1, 1)));
        assertEquals(3, marks.validated());
        assertEquals(1, marks.toValidate());
        assertEquals(13, marks.mean(), 1e-9);
        assertEquals(14, marks.median());
        assertEquals(8, marks.min());
        assertEquals(17, marks.max());
        assertEquals(0.75, marks.kept()); // 3 of the 4 proposed grades; the copy without any does not count
        assertEquals(1, marks.gap(), 1e-9); // 0 then 1 point out of 10
    }

    @Test
    void noCopy(){
        Marks marks = GradingReport.marks(List.of());
        assertEquals(0, marks.validated());
        assertTrue(Double.isNaN(marks.mean()) && Double.isNaN(marks.kept()) && Double.isNaN(marks.gap()));
    }

    @Test
    void waterFollowsEcoLogits(){
        double serverKWh = 1; // the kWh given are 1.2 times this
        assertEquals(serverKWh * (1.8 + 1.2 * 3.6737), 1.2 * serverKWh * GradingReport.WATER_L_PER_KWH, 1e-9);
    }

    @Test
    void readableUnits(){
        assertEquals("420 mg", GradingReport.readable(0.42, "g", Locale.ENGLISH));
        assertEquals("0.017 mWh", GradingReport.readable(0.000017, "Wh", Locale.ENGLISH));
        assertEquals("1.2 kWh", GradingReport.readable(1234, "Wh", Locale.ENGLISH));
        assertEquals("1 kWh", GradingReport.readable(999.6, "Wh", Locale.ENGLISH));
        assertEquals("15 Wh", GradingReport.readable(15, "Wh", Locale.ENGLISH));
        assertEquals("0 Wh", GradingReport.readable(0, "Wh", Locale.ENGLISH));
    }
}
