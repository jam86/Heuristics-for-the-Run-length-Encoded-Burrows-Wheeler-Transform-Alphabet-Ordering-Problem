import org.junit.Test;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static org.junit.Assert.assertEquals;

public class Heaps_tests {

    int factorial(int n) {
        if (n == 1) {
            return 1;
        }
        return n * factorial(n - 1);
    }

    @Test
    public void testNumberOfPermutations() {
        ArrayList<Byte> input = new ArrayList<>(List.of((byte) 'a', (byte) 'b', (byte) 'c'));
        ArrayList<ArrayList<Byte>> permuted = Heaps.getPermutedAlphabets(input);

        assertEquals(factorial(input.size()), permuted.size());
    }

    @Test
    public void testCase() {
        ArrayList<Byte> alphabet = Stream.of(65, 71, 67, 84, 77, 89, 83, 82, 78, 75, 87, 66)
                .map(e -> (byte) (((byte) e.intValue()) & 0xFF)).collect(Collectors.toCollection(ArrayList::new));
        System.err.println(Bytes.byteToRepresentableHex(alphabet));

        Heaps.getPermutedAlphabets(alphabet);
    }

}
