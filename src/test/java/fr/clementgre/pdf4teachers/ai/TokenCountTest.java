package fr.clementgre.pdf4teachers.ai;

import org.junit.jupiter.api.Test;

import java.util.Locale;

import static org.junit.jupiter.api.Assertions.*;

class TokenCountTest {

    private static final String ANSWER = "{\"choices\":[],\"usage\":{\"prompt_tokens\":1200,\"completion_tokens\":34,\"total_tokens\":1234}}";

    @Test
    void sumsTheCallsOfAJob(){
        TokenCount copy = new TokenCount(), batch = new TokenCount();
        copy.addFrom(ANSWER);
        copy.addFrom(ANSWER);
        batch.add(copy);
        batch.add(copy);
        assertEquals(4800, batch.sent());
        assertEquals(136, batch.produced());
        assertFalse(batch.isUnknown());
    }

    @Test
    void shortensBigNumbers(){
        assertEquals("999", TokenCount.shorten(999, Locale.ENGLISH));
        assertEquals("1 k", TokenCount.shorten(1000, Locale.ENGLISH));
        assertEquals("12.4 k", TokenCount.shorten(12_400, Locale.ENGLISH));
        assertEquals("999.9 k", TokenCount.shorten(999_949, Locale.ENGLISH));
        assertEquals("1 M", TokenCount.shorten(999_950, Locale.ENGLISH));
        assertEquals("1.2 M", TokenCount.shorten(1_234_000, Locale.ENGLISH));
    }

    @Test
    void readsTheFootprintAlbertGives(){
        TokenCount count = new TokenCount();
        count.addFrom(ANSWER);
        assertTrue(Double.isNaN(count.kWh()));
        String measured = "{\"usage\":{\"prompt_tokens\":18,\"completion_tokens\":2,\"impacts\":{\"kWh\":1.7e-07,\"kgCO2eq\":2e-08}}}"; // a real answer
        count.addFrom(measured);
        count.addFrom(measured);
        assertEquals(3.4e-7, count.kWh(), 1e-12);
        assertEquals(4e-8, count.kgCO2(), 1e-12);
        assertFalse(count.isUnknown());
    }

    @Test
    void anAnswerWithoutCountMakesTheTotalUnknown(){
        for(String body : new String[]{"{\"choices\":[]}", "{\"usage\":null}", "{\"usage\":{\"prompt_tokens\":\"x\"}}", "", "{{{"}){
            TokenCount count = new TokenCount();
            count.addFrom(ANSWER);
            count.addFrom(body);
            assertTrue(count.isUnknown(), body);
        }
    }
}
