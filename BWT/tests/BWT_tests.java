import org.apache.commons.lang3.ArrayUtils;
import org.junit.Test;

import java.nio.charset.StandardCharsets;
import java.util.*;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public class BWT_tests {
    // 1024 bytes of ipsum
    private final Bytes ipsumLong = new Bytes(("\n" +
            "\n" +
            "Lorem ipsum dolor sit amet, consectetur adipiscing elit. In ac gravida augue. Sed et lectus id odio volutpat vestibulum vel vitae leo. Vestibulum metus libero, iaculis id felis nec, vestibulum fringilla diam. Vestibulum faucibus nisi elit, non placerat leo interdum sit amet. Ut laoreet dolor ut congue finibus. Duis ut lorem et nisl ornare placerat et eu tellus. Nunc a tempus nulla, quis rhoncus sem. Suspendisse elementum, sem ac ultrices porta, nisi lacus facilisis ante, nec semper augue mi non ante. Vestibulum pretium ut velit ut luctus. Aenean facilisis fermentum tristique. Vestibulum eget eros et purus iaculis gravida.\n" +
            "\n" +
            "Praesent mattis molestie elit, ac faucibus erat laoreet in. Pellentesque habitant morbi tristique senectus et netus et malesuada fames ac turpis egestas. In dictum lorem ac nunc malesuada, eu faucibus est laoreet. Integer mollis orci nec semper porttitor. Nullam quis tortor urna. Mauris augue nisl, elementum quis tellus a, malesuada facilisis enim. Vivamus eu egestas metus, ac eleifend dolor. ").getBytes(StandardCharsets.UTF_8));


    @Test
    public void canTransformText() {
        Bytes inputText = new Bytes("banana".getBytes(StandardCharsets.UTF_8));
        BWT.Result transformed = BWT.transform(inputText);
        Bytes reversed = BWT.reverse(transformed);

        assertEquals(inputText, reversed);
    }

    @Test
    public void queryText() {
        Bytes inputText = new Bytes("banana".getBytes(StandardCharsets.UTF_8));
        Bytes pattern = new Bytes("an".getBytes(StandardCharsets.UTF_8));

        BWT.Result transformed = BWT.transform(new Bytes(inputText));
        BWT.QueryableBWT queryable = new BWT.QueryableBWT(transformed);
        ArrayList<BWT.QueryableBWT.QueryResult> positions = queryable.query(pattern);

        ArrayList<Integer> positionsViaIndexOf = new ArrayList<>();
        int index = 0;
        while(true) {
            index = inputText.indexOf(pattern, index);
            if (index == -1) {
                break;
            }
            positionsViaIndexOf.add(index);
            index += 1;
        }

        assertEquals(positions.size(), positionsViaIndexOf.size());

        for (BWT.QueryableBWT.QueryResult position : positions) {
            assertTrue(positionsViaIndexOf.contains(position.originalIndex));
        }
    }

    @Test
    public void queryMissingInText() {
        String inputText = "this and that";
        String pattern = "thd";

        BWT.Result transformed = BWT.transform(new Bytes(inputText.getBytes(StandardCharsets.UTF_8)));
        BWT.QueryableBWT queryable = new BWT.QueryableBWT(transformed);
        ArrayList<BWT.QueryableBWT.QueryResult> positions = queryable.query(pattern, BWT.QueryableBWT.QueryModifier.PartialSuffix);

        assertEquals(0, positions.size());
    }

    @Test
    public void queryPartialSuffix() {
        String inputText = "is and";
        String pattern = "the apsis";

        BWT.Result transformed = BWT.transform(new Bytes(inputText.getBytes(StandardCharsets.UTF_8)));
        BWT.QueryableBWT queryable = new BWT.QueryableBWT(transformed);

        ArrayList<BWT.QueryableBWT.QueryResult> positions = queryable.query(pattern, BWT.QueryableBWT.QueryModifier.PartialSuffix);

        assertEquals(1, positions.size());
        assertTrue(positions.get(0).equals(0));
        assertEquals(positions.get(0).partialMatchLength, 2);
        assertEquals(positions.get(0).partialMatchType, BWT.QueryableBWT.QueryModifier.PartialSuffix);
    }

    @Test
    public void queryPartialSuffixInRepeatedQueryString() {
        String inputText = "yyyyyyyyyy";
        String pattern = "xxyyyy";

        BWT.Result transformed = BWT.transform(new Bytes(inputText.getBytes(StandardCharsets.UTF_8)));
        BWT.QueryableBWT queryable = new BWT.QueryableBWT(transformed);

        ArrayList<BWT.QueryableBWT.QueryResult> positions = queryable.query(pattern, BWT.QueryableBWT.QueryModifier.PartialSuffix);

        assertEquals(positions.size(), 4);
        int[] lengths = {1,2,3,4};
        for (int i = 0; i < positions.size(); i++) {
            assertEquals(lengths[i], positions.get(i).partialMatchLength);
        }
    }

    @Test
    public void queryPatternHasCharactersNotInText() {
        String inputText = "abc";
        String pattern = "zxyccc";

        BWT.Result transformed = BWT.transform(new Bytes(inputText.getBytes(StandardCharsets.UTF_8)));
        BWT.QueryableBWT queryable = new BWT.QueryableBWT(transformed);

        queryable.query(pattern, BWT.QueryableBWT.QueryModifier.PartialSuffix);
    }

    @Test
    public void queryPartialPrefix() {
        String inputText = "the ap";
        String pattern = "the apsis";

        BWT.Result transformed = BWT.transform(new Bytes(inputText.getBytes(StandardCharsets.UTF_8)));
        BWT.QueryableBWT queryable = new BWT.QueryableBWT(transformed);

        ArrayList<BWT.QueryableBWT.QueryResult> positions = queryable.query(pattern, BWT.QueryableBWT.QueryModifier.PartialPrefix);

        assertEquals(1, positions.size());
        assertTrue(positions.get(0).equals(0));
        assertEquals(inputText.length(), positions.get(0).partialMatchLength);
        assertEquals(positions.get(0).partialMatchType, BWT.QueryableBWT.QueryModifier.PartialPrefix);
    }

    @Test
    public void queryPartialPrefixInRepeatedQueryString() {
        String inputText = "bbbbbbbaaa";
        String pattern = "aaaaabbb";

        BWT.Result transformed = BWT.transform(new Bytes(inputText.getBytes(StandardCharsets.UTF_8)));
        BWT.QueryableBWT queryable = new BWT.QueryableBWT(transformed);

        ArrayList<BWT.QueryableBWT.QueryResult> positions = queryable.query(pattern, BWT.QueryableBWT.QueryModifier.PartialPrefix);

        assertEquals(3, positions.size());
        int[] lengths = {1,2,3};
        int[] pos = {9,8,7};
        for (int i = 0; i < positions.size(); i++) {
            assertEquals(lengths[i], positions.get(i).partialMatchLength);
            assertEquals(pos[i], positions.get(i).originalIndex == null? -1 : positions.get(i).originalIndex);
        }
    }

    @Test
    public void queryMultipleNoRepeats() {
        /*
         * The transform for this input text ends with b and
         * was messing with ranks, this test checks that the getRank function
         * is working correctly.
         */
        Bytes inputText = new Bytes("abcaaaabbbcccbbbcccaaabbbcc".getBytes(StandardCharsets.UTF_8));
        Bytes pattern = new Bytes("bc".getBytes(StandardCharsets.UTF_8));

        BWT.Result transformed = BWT.transform(inputText);
        BWT.QueryableBWT queryable = new BWT.QueryableBWT(transformed);

        ArrayList<BWT.QueryableBWT.QueryResult> positions = queryable.query(pattern);

        int[] pos = {1, 9, 15, 24};
        assertEquals(pos.length, positions.size());
        positions.sort(Comparator.comparing(t0 -> t0.originalIndex));
        for (int i = 0; i < pos.length; i++) {
            assertEquals(pos[i], positions.get(i).originalIndex.intValue());
        }
    }

    @Test
    public void transformsMatchBetweenOriginalAndIncrementalBWT() {
        /*
         * The incremental transformations using factors should match the original method results
         */
        Random random = RandomHelper.get();
        for (int z = 0; z < 100; z++) {
            ArrayList<Byte> alphabet = new ArrayList<>();
            char b = 'a';
            for (int i = 0; i < 10; i++) {
                alphabet.add((byte)b);
                b += 1;
            }
            int textLength = 100;
            Bytes text = new Bytes(textLength);
            for (int i = 0; i < textLength; i++) {
                text.append(alphabet.get(random.nextInt(alphabet.size())));
            }

            BWT.Result r1 = BWT.transform(text, alphabet);
            BWT.Result r2 = BWT.transformIncremental((new Duval()).factor(alphabet, text), alphabet);

            assertEquals(r1.getTransformedText(), r2.getTransformedText());
        }
    }

    @Test
    public void transformIsReversibleForVaryingLengths() {
        for (int i = 0; i < 1000; i++) {
            Random random = RandomHelper.get();
            int len = random.nextInt(ipsumLong.length() * 5);
            Bytes text;
            if (len < ipsumLong.length()) {
                text = ipsumLong.slice(0, len);
            } else {
                text = new Bytes(ipsumLong);
                len -= ipsumLong.length();
                while (len > 0) {
                    if (len > ipsumLong.length()) {
                        text.append(ipsumLong);
                        len -= ipsumLong.length();
                    } else {
                        text.append(ipsumLong.slice(0, len));
                        len = 0;
                    }
                }
            }
            ArrayList<Byte> alphabet = new ArrayList<>();
            for (Byte b : text) {
                if (!alphabet.contains(b)) {
                    alphabet.add(b);
                }
            }

            for (int j = 0; j < 10; j++) {
                ArrayList<Byte> ordering = new ArrayList<>(alphabet);
                Collections.shuffle(ordering, RandomHelper.get());
                BWT.Result transform = BWT.transform(text, ordering);
                assertEquals(BWT.reverse(transform), text);
            }
        }
    }

    @Test
    public void transformsMatchBetweenSaisAndNaive() {
        /*
         * The sais transformations using factors should match the original method results
         */
        Random random = RandomHelper.get();
        ArrayList<Long> naiveTimes = new ArrayList<>();
        ArrayList<Long> saisTimes = new ArrayList<>();
        long beginTime, endTime;
        for (int z = 0; z < 100; z++) {
            int len = random.nextInt(ipsumLong.length() * 5);
            Bytes text;
            if (len < ipsumLong.length()) {
                text = ipsumLong.slice(0, len);
            } else {
                text = new Bytes(ipsumLong);
                len -= ipsumLong.length();
                while (len > 0) {
                    if (len > ipsumLong.length()) {
                        text.append(ipsumLong);
                        len -= ipsumLong.length();
                    } else {
                        text.append(ipsumLong.slice(0, len));
                        len = 0;
                    }
                }
            }
            ArrayList<Byte> alphabet = new ArrayList<>();
            for (Byte b : text) {
                if (!alphabet.contains(b)) {
                    alphabet.add(b);
                }
            }

            for (int j = 0; j < 10; j++) {
                ArrayList<Byte> ordering = new ArrayList<>(alphabet);
                Collections.shuffle(ordering, RandomHelper.get());

                beginTime = System.nanoTime();
                BWT.Result r1 = BWT.transform(text, alphabet, EnumSet.of(BWT.TransformOptions.Naive));
                endTime = System.nanoTime();
                naiveTimes.add(endTime - beginTime);
                beginTime = System.nanoTime();
                BWT.Result r2 = BWT.transform(text, alphabet);
                endTime = System.nanoTime();
                saisTimes.add(endTime - beginTime);

                assertEquals(r1.getTallyMatrix(), r2.getTallyMatrix());
                assertEquals(r1.getTransformedText(), r2.getTransformedText());
                assertEquals(r1.getColF(), r2.getColF());
            }
        }

        long naiveAvg = 0;
        for (long time : naiveTimes) {
            naiveAvg += time;
        }
        naiveAvg /= naiveTimes.size();

        long saisAvg = 0;
        for (long time : saisTimes) {
            saisAvg += time;
        }
        saisAvg /= saisTimes.size();

        if (naiveAvg != 0 && saisAvg != 0) {
            System.out.printf("Naive time %dns%n", naiveAvg);
            System.out.printf("Sais time  %dns%n", saisAvg);
            assertTrue(saisAvg < naiveAvg);
        }
    }
}
