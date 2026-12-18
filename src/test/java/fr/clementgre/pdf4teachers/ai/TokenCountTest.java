package fr.clementgre.pdf4teachers.ai;

import org.junit.jupiter.api.Test;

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
    void anAnswerWithoutCountMakesTheTotalUnknown(){
        for(String body : new String[]{"{\"choices\":[]}", "{\"usage\":null}", "{\"usage\":{\"prompt_tokens\":\"x\"}}", "", "{{{"}){
            TokenCount count = new TokenCount();
            count.addFrom(ANSWER);
            count.addFrom(body);
            assertTrue(count.isUnknown(), body);
        }
    }
}
