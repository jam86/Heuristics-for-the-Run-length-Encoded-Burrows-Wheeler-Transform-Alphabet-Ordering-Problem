import java.util.*;

public class WeightedOrderableSectionsBWT {
    public static ArrayList<Byte> run(Bytes text) {
        BWT.Result transformed = BWT.transform(text);
        Bytes textCopy = new Bytes(text);
        textCopy.append(transformed.getEndMarker());
        WrappedString wrapped = new WrappedString(textCopy);
        _Orderables orderables = getOrderables(wrapped, transformed);
        return makeOrderingFromComparables(orderables, wrapped, transformed);
    }

    private static class _Orderables {
        private final HashMap<Byte, ArrayList<_OrderableSet>> compared;
        private final HashMap<Byte, ArrayList<_OrderableSet>> comparedBySectionBegins;
        private final HashMap<Byte, ArrayList<_OrderableSet>> comparedByEndCharacter;

        public _Orderables() {
            this.compared = new HashMap<>();
            this.comparedBySectionBegins = new HashMap<>();
            this.comparedByEndCharacter = new HashMap<>();
        }

        private static class _OrderableSet {
            private final Byte b;
            private final Byte a;
            private final int i;
            private final int j;
            private final int offset;

            public _OrderableSet(Byte a, Byte b, int i, int j, int offset) {
                this.a = a;
                this.b = b;
                this.i = i;
                this.j = j;
                this.offset = offset;
            }
        }

        public void add(Byte a, Byte b, int i, int j, int offset, Byte sectionBeginByte, Byte endCharacter) {
            if (!compared.containsKey(a)) {
                compared.put(a, new ArrayList<>());
            }
            _OrderableSet orderable = new _OrderableSet(a, b, i, j, offset);
            compared.get(a).add(orderable);

            if (!comparedBySectionBegins.containsKey(sectionBeginByte)) {
                comparedBySectionBegins.put(sectionBeginByte, new ArrayList<>());
            }
            comparedBySectionBegins.get(sectionBeginByte).add(orderable);

            if (!comparedByEndCharacter.containsKey(endCharacter)) {
                comparedByEndCharacter.put(endCharacter, new ArrayList<>());
            }
            comparedByEndCharacter.get(endCharacter).add(orderable);
        }

        public ArrayList<_OrderableSet> getOrderablesWithinSection(Byte section) {
            return this.comparedBySectionBegins.get(section);
        }
    }

    /**
     * Get every compared byte in the BWT from the 2nd column onwards for common prefixes
     * @param text The original text
     * @param transformed The transformed text
     * @return A list of compared bytes
     */
    private static _Orderables getOrderables(WrappedString text, BWT.Result transformed) {
        _Orderables orderables = new _Orderables();
        addPrefixComparisons(orderables, 0, transformed.length(), text, transformed, 0);
        return orderables;
    }

    private static void addPrefixComparisons(_Orderables orderables, int sectionBegin, int sectionEnd,
                                             WrappedString text, BWT.Result transformed, int offset) {
        if (sectionBegin + 1 == sectionEnd) {
            return;
        }

        BWT.PartialSuffixArray sa = transformed.suffixArray();
        text.setOffset(sa.get(sectionBegin));
        Byte sectionBeginByte = text.getRotatedText().get(0);
        for (int i = sectionBegin; i < sectionEnd; i++) {
            text.setOffset(sa.get(i));
            Byte offsetValueI = text.getRotatedText().get(offset);
            if (offsetValueI.equals(transformed.getEndMarker())) {
                continue;
            }

            int lastRecurseJ = -1;
            for (int j = i + 1; j < sectionEnd; j++) {
                text.setOffset(sa.get(j));
                Byte offsetValueJ = text.getRotatedText().get(offset);
                if (offsetValueI.equals(transformed.getEndMarker())) {
                    continue;
                }

                if (!Objects.equals(offsetValueI, offsetValueJ)) {
                    // the first column will always contain every character in the text
                    // we only care about comparisons within sections
                    if (offset != 0) {
                        //orderables.add(offsetValueI, offsetValueJ, i, j, offset, sectionBeginByte);
                    }
                    addPrefixComparisons(orderables, i, j, text, transformed, offset + 1);
                    i = j;
                    lastRecurseJ = j;
                    text.setOffset(sa.get(i));
                    offsetValueI = text.getRotatedText().get(offset);
                }
            }

            if (lastRecurseJ != sectionEnd) {
                addPrefixComparisons(orderables, i, sectionEnd, text, transformed, offset + 1);
            }
        }
    }

    private static class _RunCounts implements Iterable<_RunCounts._Data> {
        private final PriorityQueue<_Data> counts;
        private final HashMap<Byte, ArrayList<_Data>> valsByByte;
        private final HashMap<Byte, ArrayList<_Data>> valsBySectionByte;

        private static class _Data implements Comparable<_Data> {
            private final Byte b;
            private final int count;
            private final int beginRow;
            private final Byte sectionB;
            private final _RunCounts run;

            public _Data(Byte b, int count, int beginRow, Byte sectionB, _RunCounts run) {
                this.b = b;
                this.count = count;
                this.beginRow = beginRow;
                this.sectionB = sectionB;
                this.run = run;
            }

            @Override
            public int compareTo(_Data other) {
                return Integer.compare(other.count, this.count);
            }
        }

        public _RunCounts() {
            this.counts = new PriorityQueue<>();
            this.valsByByte = new HashMap<>();
            this.valsBySectionByte = new HashMap<>();
        }

        public void add(Byte b, int count, int beginRow, Byte sectionB) {
            _Data d = new _Data(b, count, beginRow, sectionB, this);
            counts.add(d);

            if (!valsByByte.containsKey(b)) {
                valsByByte.put(b, new ArrayList<>());
            }
            valsByByte.get(b).add(d);

            if (!valsBySectionByte.containsKey(sectionB)) {
                valsBySectionByte.put(sectionB, new ArrayList<>());
            }
            valsBySectionByte.get(sectionB).add(d);

        }

        @Override
        public Iterator<_Data> iterator() {
            return this.counts.iterator();
        }

        public ArrayList<_Data> getByEndByte(Byte b) {
            return this.valsByByte.get(b);
        }

        public ArrayList<_Data> getBySectionByte(Byte b) {
            return this.valsBySectionByte.get(b);
        }
    }

    private static class _SectionIndex {
        private final int beginIndex;
        private final int endIndex;

        public _SectionIndex(int beginIndex, int endIndex) {
            this.beginIndex = beginIndex;
            this.endIndex = endIndex;
        }
    }

    /**
     * Make a total ordering using the list of compared bytes and runs in the transformed sections
     * @param orderables The list of orderable compared
     * @param text The original text with the end marker added
     * @param transformed The transformed result
     * @return A total ordering which compresses better or equal to using the Roman alphabet ordering
     */
    private static ArrayList<Byte> makeOrderingFromComparables(_Orderables orderables, WrappedString text,
                                                               BWT.Result transformed) {
        // if the characters compared in sections have the same endings then they can be set to either order
        // and we can rearrange sections to put like end chars together, avoiding the ones listed in orderables since
        // they would edit the internal arrangement of sections, though this might not matter if we are unconcerned
        // with a given section. I.e, for mississippi, we can reorder to put 's' in a run. Compares are p,s, i,p, i,s.
        // Ordering p > s moves the row ending M to be before both S characters in the L column, the S endings in the
        // S section are unaffected. Then ordering i < s, m > s makes the I and S sections join for a total run of 4.
        // Ordering i > p would allow joining the I in the P section to the end of the S section but since i < s < p
        // then we cannot order i > p. [i, s, p, m] is the final ordering.

        // find the largest number of characters with the longest existing runs, attempt to join those together
        // then recurse and try again with the current constraints, avoiding chars in orderables unless they are
        // unimportant and do not contain runs we care about.

        _RunCounts runCounts = new _RunCounts();
        calculateRunCounts(transformed, runCounts);
        HashMap<Byte, _SectionIndex> sectionIndexes = new HashMap<>();
        findSectionIndexes(transformed, sectionIndexes);

        // can sections have bytes we care about placed at either end?
        // can we order any sections to join things with the remaining alphabet?
        // can we sort internally within a section to join bytes?

        ArrayList<Ordering> potentialOrderings = new ArrayList<>();
        for (_RunCounts._Data d : runCounts) {
            if (d.count < 2) {
                break;
            }

            getSortToEndOrderings(d, potentialOrderings, true, orderables,
                                    transformed, text, sectionIndexes);
            getSortToEndOrderings(d, potentialOrderings, false, orderables,
                                    transformed, text, sectionIndexes);
        }

        return chooseTotalOrderingFromPotentialPartials(potentialOrderings);
    }

    private static ArrayList<Byte> chooseTotalOrderingFromPotentialPartials(ArrayList<Ordering> potentialOrderings) {
        return null;
    }

    /**
     * Find the ranges of the indexes of the first column of the transform where characters start and end
     * @param transformed The transformed text result
     * @param sectionBeginIndexes the output hashmap of indexes per first column byte
     */
    private static void findSectionIndexes(BWT.Result transformed, HashMap<Byte, _SectionIndex> sectionBeginIndexes) {
        Byte currentByte = null;
        Bytes fCol = transformed.getColF();
        int index = 0;
        int currentIndex = -1;
        for (Byte b : fCol) {
            if (currentByte == null) {
                currentByte = b;
                currentIndex = index;
            }

            if (!currentByte.equals(b)) {
                sectionBeginIndexes.put(currentByte, new _SectionIndex(currentIndex, index - 1));
                currentByte = b;
                currentIndex = index;
            }

            index += 1;
        }
        if (index > 0) {
            sectionBeginIndexes.put(currentByte, new _SectionIndex(currentIndex, index - 1));
        }
    }

    private static void getSortToEndOrderings(_RunCounts._Data d, ArrayList<Ordering> ordering, boolean toBottom,
                                              _Orderables orderables, BWT.Result transformed, WrappedString text,
                                              HashMap<Byte, _SectionIndex> sectionIndexes) {
        // find the list of bytes that can be sorted within the prefix of the section
        // find any bytes that are in the orderables list for the given ending since those are safe to use,
        // the end column bytes will stay grouped when ordering using orderables unless those bytes are also present
        // in a common prefix for the section

        Byte sectionB = d.sectionB;
        _SectionIndex si = sectionIndexes.get(sectionB);
        text.setOffset(0);

        if (toBottom) {
            Ordering potentialOrdering = new Ordering();
            Byte currentByte = d.sectionB;

            ArrayList<_Orderables._OrderableSet> sections = orderables.getOrderablesWithinSection(currentByte);
            for (_Orderables._OrderableSet section : sections) {
                //HashMap<Integer, Byte>
                for (int i = section.i; i < section.j; i++) {
                    //text.charAt(section.i)
                }

            }

            // need to know:
            // what characters are then at the end of each of these sections
            // is there a valid ordering that we can do that will order that char cluster to the end?
            // is there one that will group it with another one in that section?

        }

    }

    /**
     * Get the last column run counts for each byte and also store by first column byte section
     * @param transformed The transformed text
     * @param runCounts The output run counts
     */
    private static void calculateRunCounts(BWT.Result transformed, _RunCounts runCounts) {
        Byte current = null;
        int count = 1;
        int beginRow = 0;
        Bytes colF = transformed.getColF();
        for (int i = 0; i < transformed.getTransformedText().length(); i++) {
            Byte indexB = transformed.getTransformedText().get(i);
            if (indexB.equals(transformed.getEndMarker())) {
                continue;
            }

            if (current == null) {
                current = indexB;
            } else if (!current.equals(indexB)) {
                runCounts.add(current, count, beginRow, colF.get(beginRow));
                current = indexB;
                count = 1;
                beginRow = i;
            } else {
                count += 1;
            }
        }
        runCounts.add(current, count, beginRow, colF.get(beginRow));
    }
}
