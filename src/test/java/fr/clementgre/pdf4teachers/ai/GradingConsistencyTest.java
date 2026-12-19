package fr.clementgre.pdf4teachers.ai;

import fr.clementgre.pdf4teachers.ai.CopyReadings.Entry;
import fr.clementgre.pdf4teachers.ai.GradingConsistency.Copy;
import fr.clementgre.pdf4teachers.ai.GradingConsistency.Gap;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class GradingConsistencyTest {

    private static Copy copy(String name, String path, Double grade, String answer, String remark){
        return new Copy(name, grade == null ? Map.of() : Map.of(path, grade), Map.of(path, new Entry(answer, 0, 0, 0, remark, Double.NaN)));
    }

    @Test
    void findsTheSameRemarkOrAnswerWithAnotherGrade(){
        List<Gap> gaps = GradingConsistency.find(List.of(
                copy("a", "Ex 1", 0.5, "x = 3", "Unité oubliée"),
                copy("b", "Ex 1", 1.0, "x = 4", "unité  oubliée."),
                copy("c", "Ex 1", 0.5, "X = 4", "")));
        assertEquals(2, gaps.size());
        assertTrue(gaps.get(0).sameAnswer());
        assertEquals(Map.of(0.5, List.of("c"), 1.0, List.of("b")), gaps.get(0).copiesByGrade());
        assertFalse(gaps.get(1).sameAnswer());
        assertEquals(Map.of(0.5, List.of("a"), 1.0, List.of("b")), gaps.get(1).copiesByGrade());
    }

    @Test
    void ignoresSameGradesOtherLinesBlankTextsAndUngradedCopies(){
        assertTrue(GradingConsistency.find(List.of(
                copy("a", "Ex 1", 1.0, "", "Juste"),
                copy("b", "Ex 1", 1.0, " ", "Juste"),
                copy("c", "Ex 2", 0.0, "", "Juste"),
                copy("d", "Ex 1", null, "", "Juste"),
                copy("e", "Ex 1", 0.0, "", ""))).isEmpty());
    }
}
