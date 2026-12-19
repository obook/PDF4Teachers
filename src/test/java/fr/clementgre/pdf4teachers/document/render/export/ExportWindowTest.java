package fr.clementgre.pdf4teachers.document.render.export;

import org.junit.jupiter.api.Test;

import java.io.File;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ExportWindowTest {

    private static final File CLASS_A = new File("/copies/a").getAbsoluteFile(), CLASS_B = new File("/copies/b").getAbsoluteFile();

    @Test
    void proposesANewFolderNextToTheCopies(){
        assertEquals(new File(CLASS_A, "GRADED"), ExportWindow.defaultDirectory(CLASS_A, "", "", "GRADED"));
    }

    @Test
    void remembersTheFolderOfTheSameCopiesOnly(){
        assertEquals(new File("/out"), ExportWindow.defaultDirectory(CLASS_A, CLASS_A.getPath(), "/out", "GRADED"));
        assertEquals(new File(CLASS_B, "GRADED"), ExportWindow.defaultDirectory(CLASS_B, CLASS_A.getPath(), "/out", "GRADED"));
    }
}
