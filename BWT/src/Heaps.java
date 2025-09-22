import java.util.ArrayList;
import java.util.HashSet;

public class Heaps {
    /**
     * Heap's algorithm
     * doi:10.1093/comjnl/6.3.293
     * @param alphabet
     * @return
     */
    public static ArrayList<ArrayList<Byte>> getPermutedAlphabets(ArrayList<Byte> alphabet) {
        return getPermutedAlphabets(new ArrayList<>(alphabet), alphabet.size());
    }

    private static ArrayList<ArrayList<Byte>> getPermutedAlphabets(ArrayList<Byte> alphabet, int k) {
        HashSet<ArrayList<Byte>> permutations = new HashSet<>();
        if (k == 1) {
            permutations.add(new ArrayList<>(alphabet));
            return new ArrayList<>(permutations);
        }

        for (int i = 0; i < k - 1; i++) {
            permutations.addAll(getPermutedAlphabets(alphabet, k - 1));

            Byte temp;
            if (k % 2 == 1) {
                temp = alphabet.get(0);
                alphabet.set(0, alphabet.get(k - 1));
            } else {
                temp = alphabet.get(i);
                alphabet.set(i, alphabet.get(k - 1));
            }
            alphabet.set(k - 1, temp);
        }

        permutations.addAll(getPermutedAlphabets(alphabet, k - 1));

        return new ArrayList<>(permutations);
    }
}
