import org.junit.Test;

import java.util.*;

import static org.junit.Assert.assertEquals;

public class Lyndon_tests {
    @Test
    public void test_lyndon_single_char() {
        Bytes a = new Bytes("a");
        ArrayList<Byte> ordering = new ArrayList<>();
        ordering.add((byte) 'a');
        assertEquals(1, new Duval().factor(ordering, a).size());
    }

    @Test
    public void test_fda_single_char() {
        Bytes a = new Bytes("a");
        assertEquals(1, FlexiDuval.factor(a).getFactors().size());
    }
}
