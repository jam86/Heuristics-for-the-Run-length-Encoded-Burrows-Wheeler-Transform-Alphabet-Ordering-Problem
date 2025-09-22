import java.nio.charset.StandardCharsets;
import java.util.*;

import org.json.JSONObject;

public class BWT {
    public enum TransformOptions {
        NonReversable,
        Naive,
        StoreUntransformed
    }

    public static class PartialSuffixArray {
        private final LinkedHashMap<Integer, Integer> data;
        private int storageDistance = 10;
        private _TallyMatrixWrapper tallyMatrix;
        private Result result;

        private PartialSuffixArray(LinkedHashMap<Integer, Integer> data) {
            this.data = data;
        }

        public PartialSuffixArray(int[] SA, int n, Bytes text, byte[] input, Byte endMarker) {
            // the map must remain 75% full to avoid increasing the size and moving items
            this.data = new LinkedHashMap<>((int)((n + 1) * 1.4));
            this.storageDistance = SA.length / 10;
            if (this.storageDistance == 0) {
                this.storageDistance = 2;
            }

            for (int i = 0; i < n; i++) {
                int pos = SA[i] - 1;
                if (pos < 0) {
                    pos = n + pos;
                }
                if (pos == n - 1) {
                    input[i] = endMarker;
                } else {
                    input[i] = text.get(pos);
                }

                int suffixLength = n - 1 - SA[i];
                if (suffixLength % this.storageDistance == 0) {
                    this.put(i, SA[i]);
                }
            }
        }

        public PartialSuffixArray(ArrayList<Integer> rotations) {
            int n = rotations.size();

            this.data = new LinkedHashMap<>((int)((n + 1) * 1.4));

            for (int i = 0; i < n; i++) {
                int suffixLength = n - rotations.get(i) - 1;
                if (suffixLength % this.storageDistance == 0) {
                    this.put(i, rotations.get(i));
                }
            }
        }

        public String toJSON() {
            JSONObject jsonObject = new JSONObject();
            JSONObject dataObject = new JSONObject();
            for (Map.Entry<Integer, Integer> entry : this.data.entrySet()) {
                dataObject.put(String.valueOf(entry.getKey()), entry.getValue());
            }
            jsonObject.put("data", dataObject);
            return jsonObject.toString();
        }

        public static PartialSuffixArray fromJSON(String jsonString) {
            JSONObject jsonObject = new JSONObject(jsonString);
            JSONObject dataObject = jsonObject.getJSONObject("data");
            LinkedHashMap<Integer, Integer> data = new LinkedHashMap<>((int)((dataObject.length() + 1) * 1.4));
            for (Iterator<String> it = dataObject.keys(); it.hasNext(); ) {
                String key = it.next();
                data.put(Integer.valueOf(key), dataObject.getInt(key));
            }
            return new PartialSuffixArray(data);
        }

        public void setOwningResultObject(Result result) {
            this.result = result;
            this.tallyMatrix = this.result.getTallyMatrix();
        }

        private void put(Integer index, Integer value) {
            this.data.put(index, value);
        }

        private int getNextTransformLFMapping(HashMap<Byte, Integer> fColCounts, int fIndex) {
            Bytes transformed = this.result.getTransformedText();
            Byte lastColChar = transformed.get(fIndex);
            Integer lastColRank = this.tallyMatrix.getRank(lastColChar, fIndex, transformed);
            if (lastColRank == null) {
                throw new CharacterNotInAlphabetException("Character " + lastColChar + " not found in alphabet");
            }
            _RankRangeColL lastColRange = new _RankRangeColL(lastColRank, lastColRank);
            _RowIndexPairF firstColRange = new _RowIndexPairF(fColCounts, this.result.getOrdering(),
                    lastColChar, lastColRange, this.result.getEndMarker());
            return firstColRange.begin;
        }

        public Integer get(Integer index) {
            if (this.data.containsKey(index)) {
                return this.data.get(index);
            } else {
                HashMap<Byte, Integer> fColCounts = this.tallyMatrix.last();
                int currentIndex = index;
                int numLookups = 0;
                while (true) {
                    currentIndex = getNextTransformLFMapping(fColCounts, currentIndex);
                    numLookups += 1;
                    if (this.data.containsKey(currentIndex)) {
                        /* if we have a numLookups > the length of the text, then we have fully wrapped around
                           and are no longer looking at characters preceding the one we want. Instead of adding
                           the number of lookups we did, we need to subtract the number we have moved after the
                           end marker */
                        return (this.data.get(currentIndex) + numLookups) % this.size();
                    }
                }
            }
        }

        public int size() {
            return this.result.getTransformedText().length();
        }
    }

    public static class Result {
        private final WrappedString transformedText;
        private final Byte endMarker;
        private final _OrderingWrapper ordering;
        private final PartialSuffixArray partialSuffixArray;
        private WrappedString untransformed = null;
        private final _TallyMatrixWrapper tallyMatrix;

        public Result(Bytes transformedText, Byte endMarker, _OrderingWrapper ordering,
                      PartialSuffixArray partialSuffixArray) {
            this.transformedText = new WrappedString(transformedText);
            this.endMarker = endMarker;
            this.ordering = ordering;
            this.partialSuffixArray = partialSuffixArray;
            this.tallyMatrix = new _TallyMatrixWrapper(30, this);
            if (this.partialSuffixArray != null) {
                this.partialSuffixArray.setOwningResultObject(this);
            }
        }

        public String toJSON() {
            JSONObject jsonObject = new JSONObject();
            jsonObject.put("transformed", new String(this.transformedText.getOriginalText().toArray(), StandardCharsets.UTF_8));
            jsonObject.put("end", this.endMarker);
            jsonObject.put("SA", partialSuffixArray.toJSON());
            return jsonObject.toString();
        }

        public static Result fromJSON(String data, ArrayList<Byte> ordering) {
            JSONObject jsonObject = new JSONObject(data);
            Bytes transformed = new Bytes(jsonObject.getString("transformed").getBytes(StandardCharsets.UTF_8));
            Byte endMarker = (byte) jsonObject.getInt("end");
            PartialSuffixArray partialSuffixArray = PartialSuffixArray.fromJSON(jsonObject.getString("SA"));
            _OrderingWrapper orderingWrapper = new _OrderingWrapper(ordering);
            orderingWrapper.addFirst(endMarker);
            return new Result(transformed, endMarker, orderingWrapper, partialSuffixArray);
        }

        public Bytes getTransformedText() {
            return transformedText.getOriginalText();
        }

        public WrappedString getTransformedWrappedString() {
            return transformedText;
        }

        @SuppressWarnings("unused")
        public Byte getEndMarker() {
            return endMarker;
        }

        public int length() {
            return transformedText.length();
        }

        public _OrderingWrapper getOrdering() {
            return this.ordering;
        }

        public void setUntransformedText(WrappedString untransformed) {
            this.untransformed = untransformed;
        }

        /**
         * Return the row of the output matrix for the given row index
         * @param rowIndex The output row of the matrix
         * @return A Bytes object of the specified row in the output matrix
         */
        @Deprecated
        public Bytes getTransformRow(int rowIndex) {
            if (rowIndex >= this.partialSuffixArray.size() || rowIndex < 0) {
                throw new IndexOutOfBoundsException();
            }

            if (this.untransformed == null) {
                throw new IllegalStateException("No untransformed set");
            }

            //int indexKey = this.partialSuffixArray.getRowIndex(rowIndex);
            Integer suffixIndex = this.partialSuffixArray.get(rowIndex);
            this.untransformed.setOffset(suffixIndex);
            return this.untransformed.getRotatedText();
        }

        public Integer getTransformRowIndex(int rowIndex) {
            if (rowIndex >= this.partialSuffixArray.size() || rowIndex < 0) {
                throw new IndexOutOfBoundsException();
            }

            //int indexKey = this.partialSuffixArray.getRowIndex(rowIndex);
            return this.partialSuffixArray.get(rowIndex);
        }

        public _TallyMatrixWrapper getTallyMatrix() {
            return this.tallyMatrix;
        }

        @Deprecated
        public Bytes getColF() {
            ArrayList<Integer> rotationsColF = new ArrayList<>();
            for (int i = 0; i < this.length(); i++) {
                rotationsColF.add(i);
            }

            WrappedString transformedWrapped = this.getTransformedWrappedString();
            rotationsColF.sort(new BWTStringComparator(transformedWrapped, this.getOrdering()));

            /// TODO: optimise this away
            Bytes colFCopyBuilder = new Bytes(this.length());
            transformedWrapped.setOffset(0);
            for (int i = 0; i < this.length(); i++) {
                colFCopyBuilder.append(transformedWrapped.charAt(rotationsColF.get(i)));
            }

            /// TODO: replace this with a tally of the chars in the string instead?
            return colFCopyBuilder;
        }

        public PartialSuffixArray suffixArray() {
            return this.partialSuffixArray;
        }

        private static class OrderingSection implements Comparable<OrderingSection> {
            final int beginIndex, endIndex;
            final Byte beginChar;
            final Byte endChar;
            final Byte fColChar;
            public boolean cannotMoveLess, cannotMoveGreater;
            private final ArrayList<OrderingSection> previousMovementConsiderationsLess;
            private final ArrayList<OrderingSection> previousMovementConsiderationsGreater;
            final int runLengthBegin, runLengthEnd;

            public OrderingSection(WrappedString transformed, int index, int endPos, Byte fColChar, HashMap<Integer, Integer> partialSuffixArray, Byte endMarker, WrappedString originalWrapped) {
                beginIndex = index;
                endIndex = endPos;
                beginChar = transformed.charAt(index);
                endChar = transformed.charAt(endPos);
                this.fColChar = fColChar;
                cannotMoveLess = false;
                cannotMoveGreater = false;
                previousMovementConsiderationsLess = new ArrayList<>();
                previousMovementConsiderationsGreater = new ArrayList<>();

                HashMap<Integer, HashSet<Byte>> comparedCharactersPerPositionInRightContext = new HashMap<>();
                HashMap<Byte, HashSet<Byte>> rightContextCharacters = new HashMap<Byte, HashSet<Byte>>();
                for (int i = beginIndex; i <= endIndex; i++) {
                    int offset = partialSuffixArray.get(i);
                    originalWrapped.setOffset(offset);
                    Byte transformedChar = transformed.charAt(i);
                    if (!rightContextCharacters.containsKey(transformedChar)) {
                        rightContextCharacters.put(transformedChar, new HashSet<>());
                    }
                    Byte c = null;
                    for (int j = 0; j < transformed.getLength(); j++) {
                        c = originalWrapped.charAt(j);
                        if (Objects.equals(c, endMarker)) {
                            break;
                        }
                        if (!comparedCharactersPerPositionInRightContext.containsKey(j)) {
                            comparedCharactersPerPositionInRightContext.put(j, new HashSet<>());
                        }
                        comparedCharactersPerPositionInRightContext.get(j).add(c);
                        rightContextCharacters.get(transformedChar).add(c);
                    }
                }
                originalWrapped.setOffset(0);

                int run = 0;
                for (int i = beginIndex; i < endIndex; i++) {
                    if (!Objects.equals(transformed.charAt(i), beginChar)) {
                        break;
                    }
                    run += 1;
                }
                runLengthBegin = run;

                run = 0;
                for (int i = endIndex; i > beginIndex; i--) {
                    if (!Objects.equals(transformed.charAt(i), beginChar)) {
                        break;
                    }
                    run += 1;
                }
                runLengthEnd = run;
            }

            public void addConsideredSectionMovement(OrderingSection section, boolean movementIsAbove,
                                                     HashMap<Character, OrderingSection> orderingSections) {
                if (movementIsAbove) {
                    previousMovementConsiderationsLess.add(section);
                } else {
                    previousMovementConsiderationsGreater.add(section);
                }
            }

            public boolean hasConsideredMoving(OrderingSection section, boolean movementIsAbove) {
                if (movementIsAbove) {
                    return previousMovementConsiderationsLess.contains(section);
                } else {
                    return previousMovementConsiderationsGreater.contains(section);
                }
            }

            public void resetMovementConsiderationsLess() {
                previousMovementConsiderationsLess.clear();
            }

            public void resetMovementConsiderationsGreater() {
                previousMovementConsiderationsGreater.clear();
            }

            public boolean hasPreviousMovements(boolean movementIsAbove) {
                if (movementIsAbove) {
                    return !previousMovementConsiderationsLess.isEmpty();
                } else {
                    return !previousMovementConsiderationsGreater.isEmpty();
                }
            }

            @Override
            public int compareTo(OrderingSection orderingSection) {
                return this.fColChar.compareTo(orderingSection.fColChar);
            }
        }

        private boolean isValidMovement(OrderingSection movementChoice, int pos0, int pos1,
                                        ArrayList<Byte> totalOrdering, Ordering partialOrdering) {
            if (pos0 + 1 == pos1 || pos1 - 1 == pos0) {
                // don't just move sections back to the same position that it's in currently
                return false;
            }

            boolean willContinue = false;
            int maxpos = Math.max(pos0, pos1);
            int minpos = Math.min(pos0, pos1);
            for (int i = maxpos; i >= minpos; i--) {
                assert partialOrdering != null;
                if (!partialOrdering.isNotAssigned(movementChoice.fColChar, totalOrdering.get(i))) {
                    if (partialOrdering.isLessThan(totalOrdering.get(i), movementChoice.fColChar)) {
                        movementChoice.cannotMoveLess = true;
                        if (i != minpos) {
                            willContinue = true;
                        }
                    } else {
                        //movementChoice.cannotMoveGreater = true;
                        // the character is strictly < than the movement position
                        willContinue = true;
                    }
                    if (movementChoice.cannotMoveLess && movementChoice.cannotMoveGreater) {
                        willContinue = true;
                    }
                    break;
                }
            }

            return !willContinue;
        }

        static class _SectionWrapping implements Comparable<_SectionWrapping> {
            private final OrderingSection section;
            private final int combinedRunLength;

            public _SectionWrapping(OrderingSection otherSection, OrderingSection section, boolean isBecomingLeast) {
                this.section = otherSection;

                if (isBecomingLeast) {
                    combinedRunLength = otherSection.runLengthEnd + section.runLengthBegin;
                } else {
                    combinedRunLength = otherSection.runLengthBegin + section.runLengthEnd;
                }
            }

            @Override
            public int compareTo(_SectionWrapping other) {
                return Integer.compare(this.combinedRunLength, other.combinedRunLength);
            }

            OrderingSection getSection() {
                return section;
            }

            public int length() {
                return this.section.endIndex - this.section.beginIndex;
            }
        }

        private static class OrderingSolutionSection implements Comparable<OrderingSolutionSection>, Cloneable {
            public LinkedList<OrderingSection> ordering;
            public ArrayList<Character> remainingUnassigned;
            private final Ordering partialOrdering;
            private HashMap<Character, _allowedAssignmentSet> cachedAssignmentComparisons;
            private final ArrayList<Character> assignable;

            public OrderingSolutionSection(OrderingSection initialStart, ArrayList<Character> assignable, Ordering partialOrdering) {
                ordering = new LinkedList<>();
                ordering.add(initialStart);
                remainingUnassigned = (ArrayList<Character>) assignable.clone();
                remainingUnassigned.remove(initialStart.fColChar);
                this.partialOrdering = partialOrdering;
                this.assignable = assignable;
                cacheAssignmentComparisons(remainingUnassigned);
            }

            @Override
            public int compareTo(OrderingSolutionSection other) {
                return Integer.compare(this.countTotalRuns(), other.countTotalRuns());
            }

            @Override
            public boolean equals(Object object) {
                if (!(object instanceof  OrderingSolutionSection)) {
                    throw new IllegalStateException();
                }
                OrderingSolutionSection other = (OrderingSolutionSection) object;
                return other.ordering.equals(this.ordering);
            }

            public int countTotalRuns() {
                int runs = 0;
                for (OrderingSection section : ordering) {
                    runs += section.runLengthBegin + section.runLengthEnd;
                }
                return runs;
            }

            public ArrayList<Byte> getOrdering() {
                ArrayList<Byte> ordering = new ArrayList<>();
                for (OrderingSection section : this.ordering) {
                    ordering.add(section.fColChar);
                }
                return ordering;
            }

            @Override
            public String toString() {
                StringBuilder sb = new StringBuilder();
                for (Byte c : this.getOrdering()) {
                    sb.append(c);
                }
                return sb.toString();
            }

            @Override
            public OrderingSolutionSection clone() {
                OrderingSolutionSection other = null;
                try {
                    other = (OrderingSolutionSection) super.clone();
                } catch (CloneNotSupportedException e) {
                    e.printStackTrace();
                }
                assert other != null;
                other.remainingUnassigned = new ArrayList<>(this.remainingUnassigned);
                other.ordering = new LinkedList<>(this.ordering);
                return other;
            }

            public void addLeast(_SectionWrapping candidate) {
                this.ordering.addFirst(candidate.section);
                this.remainingUnassigned.remove(candidate.section.fColChar);
                cacheAssignmentComparisons(remainingUnassigned);
            }

            public void addMost(_SectionWrapping candidate) {
                this.ordering.addLast(candidate.section);
                this.remainingUnassigned.remove(candidate.section.fColChar);
                cacheAssignmentComparisons(remainingUnassigned);
            }

            public Byte currentBeginChar() {
                return ordering.getFirst().beginChar;
            }

            public Byte currentEndChar() {
                return ordering.getLast().endChar;
            }

            private void cacheAssignmentComparisons(ArrayList<Character> characters) {
                /*cachedAssignmentComparisons = new HashMap<>();

                for (Character c : characters) {
                    boolean canBeMost = true, canBeLeast = true;
                    for (OrderingSection currentSection : this.ordering) {
                        if (!partialOrdering.isNotAssigned(c, currentSection.fColChar)) {
                            if (partialOrdering.isLessThan(c, currentSection.fColChar)) {
                                canBeMost = false;
                            } else {
                                canBeLeast = false;
                            }
                        }

                        if (!(canBeLeast || canBeMost)) {
                            break;
                        }
                    }

                    cachedAssignmentComparisons.put(c, new _allowedAssignmentSet(canBeLeast, canBeMost));
                }*/
            }

            public _allowedAssignmentSet checkAssignmentAllowed(OrderingSection otherSection) {
                //return cachedAssignmentComparisons.get(otherSection.fColChar);
                return checkAssignmentAllowed(otherSection.fColChar);
            }

            public _allowedAssignmentSet checkAssignmentAllowed(Byte fColChar) {
                boolean canBeMost = true, canBeLeast = true;
                for (OrderingSection currentSection : this.ordering) {
                    if (!partialOrdering.isNotAssigned(fColChar, currentSection.fColChar)) {
                        if (partialOrdering.isLessThan(fColChar, currentSection.fColChar)) {
                            canBeMost = false;
                        } else {
                            canBeLeast = false;
                        }
                    }

                    if (!(canBeLeast || canBeMost)) {
                        break;
                    }
                }
                return new _allowedAssignmentSet(canBeLeast, canBeMost);
                //return cachedAssignmentComparisons.get(fColChar);
            }

            public int length() {
                return ordering.size();
            }

            public boolean isDisjoint(OrderingSolutionSection otherSection) {
                for (Byte c1 : this.getOrdering()) {
                    for (Byte c2 : otherSection.getOrdering()) {
                        if (c1.equals(c2)) {
                            return false;
                        }
                    }
                }
                return true;
            }

            public ArrayList<Character> getUnassigned() {
                return remainingUnassigned;
            }

            public LinkedList<OrderingSection> getSections() {
                return this.ordering;
            }

            public void suborder(int begin, int end) {
                this.ordering = (LinkedList<OrderingSection>) this.ordering.subList(begin, end);
                this.cacheAssignmentComparisons(this.assignable);
            }

            static class _allowedAssignmentSet {
                public final boolean canBeLeast, canBeMost;

                public _allowedAssignmentSet(boolean canBeLeast, boolean canBeMost) {
                    this.canBeLeast = canBeLeast;
                    this.canBeMost = canBeMost;
                }
            }

            public void finalise() {
                cacheAssignmentComparisons(assignable);
            }

            public static Comparator<OrderingSolutionSection> comparator() {
                return (t0, t1) -> {
                    int l0 = t0.ordering.size();
                    int l1 = t1.ordering.size();
                    for (int i = 0; i < Math.min(l0, l1); i++) {
                        int c = t0.ordering.get(i).compareTo(t1.ordering.get(i));
                        if (c != 0) {
                            return c;
                        }
                    }
                    return Integer.compare(l0, l1);
                };
            }
        }

        /*public ArrayList<Byte> orderingRLEGreedilyApproximate(Ordering orderingInput, Bytes originalText) {
            ArrayList<Byte> totalOrdering = ordering.getTotalOrdering();
            if (totalOrdering == null) {
                throw new IllegalStateException();
            }
            _OrderingWrapper partialOrderingWrapped = new _OrderingWrapper(orderingInput.clone());
            partialOrderingWrapped.addFirst(endMarker);
            Ordering partialOrdering = partialOrderingWrapped.getPartialOrdering();
            assert partialOrdering != null;

            WrappedString transformed = getTransformedWrappedString();
            Bytes textWithEndMarker = new Bytes(originalText);
            textWithEndMarker.append(endMarker);
            WrappedString originalWrapped = new WrappedString(textWithEndMarker);
            HashMap<Byte, OrderingSection> orderingSections = new HashMap<>();
            HashMap<Byte, Integer> charCounts = new HashMap<>();
            for (Byte c : transformed.getOriginalText()) {
                if (!charCounts.containsKey(c)) {
                    charCounts.put(c, 0);
                }
                charCounts.put(c, charCounts.get(c) + 1);
            }
            int index = 0;
            for (Byte c : totalOrdering) {
                if (!charCounts.containsKey(c)) {
                    // the transformed text might not use every character in the ordering if it's a factor
                    continue;
                }
                int endPos = charCounts.get(c) - 1 + index;
                orderingSections.put(c, new OrderingSection(transformed, index, endPos, c, this.partialSuffixArray, this.endMarker, originalWrapped));
                index = endPos + 1;
            }
            LinkedHashMap<Byte, Integer> sortedCharCounts = new LinkedHashMap<>();
            charCounts.entrySet().stream()
                    .sorted(Map.Entry.comparingByValue())
                    .forEachOrdered(x -> sortedCharCounts.put(x.getKey(), x.getValue()));
            charCounts = null;
            ArrayList<Byte> sectionKeyOrdering = new ArrayList<>(orderingSections.keySet());

            // For each section, find the characters which are able to be put in runs, find the order that they would
            // need to have to be in that run, return a list of the possible orderings for that run
            // and do this for all possible runs within the section L column. We can then pick good ones from that,
            // that are still valid for the rest of the orderings, and we may also be able to order the sections
            // among each other using these possible runs as in the previous attempt if we can fix a good end char


            LinkedList<OrderingSection> sectionOrdering = new LinkedList<>();
            OrderingSection currentSection = orderingSections.get(this.endMarker);
            sectionOrdering.add(currentSection);
            Ordering workingPartialOrdering = partialOrdering.clone();

            for (OrderingSection section : orderingSections.values()) {
                Ordering orderingTemp = workingPartialOrdering.clone();
                //ArrayList<> sectionRowOrderings = section.updateAndOrderByPartial(orderingTemp);
                //if (currentSection.endChar
            }



            return null;
        }*/

//        public ArrayList<Character> optimiseFlatteningForRLE(FlexiDuval.Ordering orderingInput) {
//            ArrayList<Character> totalOrdering = ordering.getTotalOrdering();
//            if (totalOrdering == null) {
//                throw new IllegalStateException();
//            }
//            _OrderingWrapper partialOrderingWrapped = new _OrderingWrapper(orderingInput.clone());
//            partialOrderingWrapped.addFirst(endMarker);
//            FlexiDuval.Ordering partialOrdering = partialOrderingWrapped.getPartialOrdering();
//            assert partialOrdering != null;
//
//            String transformed = getTransformedText();
//            HashMap<Character, OrderingSection> orderingSections = new HashMap<>();
//            HashMap<Character, Integer> charCounts = new HashMap<>();
//            for (Character c : transformed.toCharArray()) {
//                if (!charCounts.containsKey(c)) {
//                    charCounts.put(c, 0);
//                }
//                charCounts.put(c, charCounts.get(c) + 1);
//            }
//            int index = 0;
//            for (Character c : totalOrdering) {
//                if (!charCounts.containsKey(c)) {
//                    // the transformed text might not use every character in the ordering if it's a factor
//                    continue;
//                }
//                int endPos = charCounts.get(c) - 1 + index;
//                orderingSections.put(c, new OrderingSection(transformed, index, endPos, c));
//                index = endPos + 1;
//            }
//            ArrayList<Character> sectionKeyOrdering = new ArrayList<>(orderingSections.keySet());
//
//            TreeSet<OrderingSolutionSection> possibleSolutionCombinations = new TreeSet<>(OrderingSolutionSection.comparator());
//            for (OrderingSection section : orderingSections.values()) {
//                TreeSet<OrderingSolutionSection> currentConsideringSectionOrderings = new TreeSet<>(OrderingSolutionSection.comparator());
//                currentConsideringSectionOrderings.add(new OrderingSolutionSection(section, sectionKeyOrdering,
//                        partialOrdering));
//
//                TreeSet<OrderingSolutionSection> nextConsideringSectionOrderings = new TreeSet<>(OrderingSolutionSection.comparator());
//                boolean firstLoop = true;
//                while (!nextConsideringSectionOrderings.isEmpty() || firstLoop) {
//                    firstLoop = false;
//                    nextConsideringSectionOrderings = new TreeSet<>(OrderingSolutionSection.comparator());
//                    for (OrderingSolutionSection currentSolutionSet : currentConsideringSectionOrderings) {
//                        ArrayList<Character> remainingUnassigned =
//                                new ArrayList<>(currentSolutionSet.getUnassigned());
//
//                        /*PriorityQueue<_SectionWrapping> movementCandidacyLess =
//                                new PriorityQueue<>(11, Collections.reverseOrder());
//                        PriorityQueue<_SectionWrapping> movementCandidacyGreater =
//                                new PriorityQueue<>(11, Collections.reverseOrder());*/
//                        ArrayList<_SectionWrapping> movementCandidacyLess = new ArrayList<>();
//                        ArrayList<_SectionWrapping> movementCandidacyGreater = new ArrayList<>();
//                        for (Character otherSectionCharacter : remainingUnassigned) {
//                            OrderingSection otherSection = orderingSections.get(otherSectionCharacter);
//
//                            boolean canBeLeast = currentSolutionSet.currentBeginChar() == otherSection.endChar,
//                                    canBeMost = currentSolutionSet.currentEndChar() == otherSection.beginChar;
//
//                            if (!(canBeLeast || canBeMost)) {
//                                continue;
//                            }
//
//                            OrderingSolutionSection._allowedAssignmentSet assignmentAllowances
//                                    = currentSolutionSet.checkAssignmentAllowed(otherSection);
//                            canBeLeast &= assignmentAllowances.canBeLeast;
//                            canBeMost &= assignmentAllowances.canBeMost;
//
//                            if (canBeLeast) {
//                                movementCandidacyLess.add(
//                                        new _SectionWrapping(otherSection, section, true));
//                            }
//
//                            if (canBeMost) {
//                                movementCandidacyGreater.add(
//                                        new _SectionWrapping(otherSection, section, false));
//                            }
//                        }
//
//                        if (!movementCandidacyLess.isEmpty()) {
//                            int i = 0;
//                            for (_SectionWrapping candidate : movementCandidacyLess) {
//                                /// TODO: we need another data structure to store the orderings or to store less of them
//                                if (candidate.combinedRunLength <= 3 || candidate.length() < 5) {
//                                    continue;
//                                }
//                                //if (i == 1) {
//                                    //break;
//                                //}
//                                OrderingSolutionSection newOrderingSolution = currentSolutionSet.clone();
//                                newOrderingSolution.addLeast(candidate);
//
//                                // all remaining chars must remain positionable with this new section
//                                boolean valid = true;
//                                for (Character c : newOrderingSolution.getUnassigned()) {
//                                    boolean canBeLeast, canBeMost;
//                                    OrderingSolutionSection._allowedAssignmentSet assignmentAllowances
//                                            = newOrderingSolution.checkAssignmentAllowed(c);
//                                    canBeLeast = assignmentAllowances.canBeLeast;
//                                    canBeMost = assignmentAllowances.canBeMost;
//                                    if (!(canBeLeast || canBeMost)) {
//                                        valid = false;
//                                        break;
//                                    }
//                                }
//
//                                if (valid) {
//                                /*if (!nextConsideringSectionOrderings.contains(newOrderingSolution)
//                                        && !possibleSolutionCombinations.contains(newOrderingSolution)) {*/
//                                    nextConsideringSectionOrderings.add(newOrderingSolution);
//                                    //}
//                                }
//                                i++;
//                            }
//                        }
//
//                        if (!movementCandidacyGreater.isEmpty()) {
//                            int i = 0;
//                            for (_SectionWrapping candidate : movementCandidacyGreater) {
//                                if (candidate.combinedRunLength <= 3 || candidate.length() < 5) {
//                                    continue;
//                                }
//                                //if (i == 1) {
//                                    //break;
//                                //}
//                                OrderingSolutionSection newOrderingSolution = currentSolutionSet.clone();
//                                newOrderingSolution.addMost(candidate);
//
//                                boolean valid = true;
//                                for (Character c : newOrderingSolution.getUnassigned()) {
//                                    boolean canBeLeast, canBeMost;
//                                    OrderingSolutionSection._allowedAssignmentSet assignmentAllowances
//                                            = newOrderingSolution.checkAssignmentAllowed(c);
//                                    canBeLeast = assignmentAllowances.canBeLeast;
//                                    canBeMost = assignmentAllowances.canBeMost;
//                                    if (!(canBeLeast || canBeMost)) {
//                                        valid = false;
//                                        break;
//                                    }
//                                }
//
//                                if (valid) {
//                                /*if (!nextConsideringSectionOrderings.contains(newOrderingSolution)
//                                        && !possibleSolutionCombinations.contains(newOrderingSolution)) {*/
//                                    nextConsideringSectionOrderings.add(newOrderingSolution);
//                                    //}
//                                }
//                                i++;
//                            }
//                        }
//
//                        if (movementCandidacyLess.isEmpty() && movementCandidacyGreater.isEmpty()) {
//                            if (currentSolutionSet.length() != 1) {
//                                currentSolutionSet.finalise();
//                                possibleSolutionCombinations.add(currentSolutionSet);
//                            }
//                        }
//                    }
//
//                    if (!nextConsideringSectionOrderings.isEmpty()) {
//                        currentConsideringSectionOrderings = nextConsideringSectionOrderings;
//                    }
//                }
//
//                for (OrderingSolutionSection s : currentConsideringSectionOrderings) {
//                    if (s.length() != 1) {
//                        s.finalise();
//                        possibleSolutionCombinations.add(s);
//                    }
//                }
//            }
//
//            /*HashMap<Character, PriorityQueue<OrderingSolutionSection>> relationList = new HashMap<>();
//            for (Character c : totalOrdering) {
//                relationList.put(c, new PriorityQueue<>(11, Collections.reverseOrder()));
//            }
//            for (OrderingSolutionSection section : possibleSolutionCombinations) {
//                relationList.get(section.getOrdering().get(0)).add(section);
//            }
//
//
//            while (true) {
//                HashSet<Character> chosenCharacters = new HashSet<>();
//                ArrayList<String> orderingSectionChoices = new ArrayList<>();
//                for (Character c : totalOrdering) {
//                    if (chosenCharacters.contains(c)) {
//                        continue;
//                    }
//                    PriorityQueue<OrderingSolutionSection> relations = relationList.get(c);
//                    if (relations.isEmpty()) {
//                        orderingSectionChoices.add(String.valueOf(c));
//                    } else {
//                        OrderingSolutionSection section = relations.peek();
//                        orderingSectionChoices.add(section.toString());
//                    }
//                }
//
//                boolean valid = false;
//                for (int i = 0; i < 100; i++) {
//                    if (orderingSolutionSectionIsValidPermutation(orderingSectionChoices)) {
//                        valid = true;
//                        break;
//                    }
//                    Collections.shuffle(orderingSectionChoices);
//                }
//                if (valid) {
//                    ArrayList<Character> outputOrdering = new ArrayList<>();
//                    for (String s : orderingSectionChoices) {
//                        for (Character c : s.toCharArray()) {
//                            outputOrdering.add(c);
//                        }
//                    }
//                    return outputOrdering;
//                } else {
//                    /// TODO: mark some orderings as not compatible
//                    String longestSection;
//                    int longestSectionLength = 0;
//
//                }
//            }
//            return null;*/
//
//
//            /*ArrayList<BitSet> population = new ArrayList<>();
//            Random random = new Random();
//            for (int i = 0; i < 10; i++) {
//                BitSet bits = new BitSet();
//                for (int j = 0; j < possibleSolutionCombinations.size(); j++) {
//                    if (random.nextInt(2) == 1) {
//                        bits.set(j);
//                    }
//                }
//            }*/
//
//            /*for (OrderingSolutionSection section : possibleSolutionCombinations) {
//                HashMap<Character, Integer> splitPositions = new HashMap<>();
//                for (Character c : section.getUnassigned()) {
//                    boolean canBeMost = true, canBeLeast = true;
//                    Integer splittingPosMost = null, splittingPosLeast = null;
//                    LinkedList<OrderingSection> sections = section.getSections();
//                    boolean invalidSection = false;
//                    for (int i = 0; i < sections.size(); i++) {
//                        OrderingSection currentSection = sections.get(i);
//                        if (!partialOrdering.isNotAssigned(c, currentSection.fColChar)) {
//                            if (partialOrdering.isLessThan(c, currentSection.fColChar)) {
//                                if (!canBeLeast) {
//                                    // must break now
//                                    // this > some of the string, < this position in the string
//                                }
//                                canBeMost = false;
//                            } else {
//                                if (!canBeMost) {
//                                    // must also break here
//                                    // this < some of the string, > this position in the string
//                                    invalidSection = true;
//                                    break;
//                                }
//                                canBeLeast = false;
//                            }
//                        }
//
//                        if (!(canBeLeast || canBeMost)) {
//                            invalidSection = true;
//                            break;
//                        }
//
//                        if (!canBeLeast) {
//                            splittingPosLeast = i;
//                        }
//                        if (!canBeMost) {
//                            splittingPosMost = i;
//                        }
//                    }
//
//
//                }
//            }*/
//
//
//            OrderingSolutionSection[] possibleSolutionCombinationsSet
//                    = new OrderingSolutionSection[possibleSolutionCombinations.size()];
//            possibleSolutionCombinations.toArray(possibleSolutionCombinationsSet);
//            possibleSolutionCombinations = null;
//
//            ArrayList<ArrayList<Integer>> exclusiveSets = new ArrayList<>();
//            for (int i = 0; i < possibleSolutionCombinationsSet.length; i++) {
//                OrderingSolutionSection section = possibleSolutionCombinationsSet[i];
//                ArrayList<Integer> set = new ArrayList<>();
//                for (int j = 0; j < possibleSolutionCombinationsSet.length; j++) {
//                    OrderingSolutionSection otherSection = possibleSolutionCombinationsSet[j];
//                    if (otherSection.equals(section)) {
//                        continue;
//                    }
//                    if (section.isDisjoint(otherSection)) {
//                        set.add(j);
//                        /// TODO: also add to the other set
//                    }
//                }
//                set.add(i);
//                exclusiveSets.add(set);
//            }
//
//            Random random = new Random();
//            BitSet currentIndividual = new BitSet();
//            int exclusiveSetId = random.nextInt(exclusiveSets.size());
//            ArrayList<Integer> exclusiveSet = exclusiveSets.get(exclusiveSetId);
//            for (int j = 0; j < exclusiveSet.size(); j++) {
//                if (random.nextInt(100) < 20) {
//                    currentIndividual.set(exclusiveSet.get(j));
//                }
//            }
//            int currentFitness = -1;//totalOrderingFitness(currentIndividual, possibleSolutionCombinationsSet);
//
//            ArrayList<Character> currentOrderingPermutation
//                    = evolveOrderingPermutation(currentIndividual, possibleSolutionCombinationsSet, totalOrdering, partialOrdering);
//            boolean firstRun = true;
//            while (currentOrderingPermutation == null || firstRun || currentFitness == 0) {
//                firstRun = false;
//                for (int i = 0; i < 100; i++) {
//                    exclusiveSetId = random.nextInt(exclusiveSets.size());
//                    exclusiveSet = exclusiveSets.get(exclusiveSetId);
//                    BitSet newIndividual = new BitSet();
//                    int numSelected = 0;
//                    while (numSelected == 0) {
//                        for (Integer integer : exclusiveSet) {
//                            if (random.nextInt(100) < 20) {
//                                newIndividual.set(integer);
//                                numSelected += 1;
//                            }
//                        }
//                    }
//                    int newFitness = totalOrderingFitness(newIndividual, possibleSolutionCombinationsSet);
//                    if (newFitness > currentFitness) {
//                        ArrayList<Character> newOrderingPermutation =
//                                evolveOrderingPermutation(newIndividual, possibleSolutionCombinationsSet, totalOrdering, partialOrdering);
//                        if (newOrderingPermutation == null) {
//                            continue;
//                        }
//                        currentIndividual = newIndividual;
//                        currentFitness = newFitness;
//                        currentOrderingPermutation = newOrderingPermutation;
//                    }
//                }
//            }
//
//            return currentOrderingPermutation;
//            //return null;
//        }

        private ArrayList<Byte> evolveOrderingPermutation(BitSet set, OrderingSolutionSection[]
                possibleSolutionCombinations, ArrayList<Byte> totalAlphabet, Ordering ordering) {
            Random random = RandomHelper.get();
            LinkedList<OrderingSolutionSection> constructingOrdering = new LinkedList<>();
            for (int i = set.nextSetBit(0); i >= 0; i = set.nextSetBit(i+1)) {
                if (constructingOrdering.isEmpty()) {
                    constructingOrdering.add(possibleSolutionCombinations[i]);
                } else {
                    if (random.nextBoolean()) {
                        constructingOrdering.addFirst(possibleSolutionCombinations[i]);
                    } else {
                        constructingOrdering.addLast(possibleSolutionCombinations[i]);
                    }
                }
            }

            ArrayList<OrderingSolutionSection> orderingSolutionSectionArrayList = new ArrayList<>(constructingOrdering);
            HashSet<Byte> alphabetRemaining = new HashSet<>(totalAlphabet);
            ArrayList<Byte> totalOrder = new ArrayList<>();
            for (int j = 0; j < orderingSolutionSectionArrayList.size(); j++) {
                OrderingSolutionSection section = orderingSolutionSectionArrayList.get(j);
                if (totalOrder.isEmpty()) {
                    totalOrder.addAll(section.getOrdering());
                    continue;
                }

                boolean isLeast = false, isMost = false;
                boolean isValid = true;
                ArrayList<Byte> sectionOrdering = section.getOrdering();
                boolean broken = false;
                for (int i = 0, sectionOrderingSize = sectionOrdering.size(); i < sectionOrderingSize; i++) {
                    Byte c1 = sectionOrdering.get(i);
                    for (Byte c2 : totalOrder) {
                        if (broken) {
                            break;
                        }
                        if (!ordering.isNotAssigned(c1, c2)) {
                            if (ordering.isLessThan(c1, c2)) {
                                if (isMost) {
                                    // not valid, break here
                                    OrderingSolutionSection sectionLeastPart =
                                            (OrderingSolutionSection) sectionOrdering.clone();
                                    sectionLeastPart.suborder(0, i);
                                    OrderingSolutionSection sectionGreaterPart =
                                            (OrderingSolutionSection) sectionOrdering.clone();
                                    sectionLeastPart.suborder(i + 1, sectionGreaterPart.length());
                                    orderingSolutionSectionArrayList.set(j, sectionLeastPart);
                                    orderingSolutionSectionArrayList.add(sectionGreaterPart);
                                    broken = true;
                                    continue;
                                }
                                isLeast = true;
                            } else {
                                if (isLeast) {
                                    // not valid, break here
                                    OrderingSolutionSection sectionLeastPart =
                                            (OrderingSolutionSection) sectionOrdering.clone();
                                    sectionLeastPart.suborder(0, i);
                                    OrderingSolutionSection sectionGreaterPart =
                                            (OrderingSolutionSection) sectionOrdering.clone();
                                    sectionLeastPart.suborder(i + 1, sectionGreaterPart.length());
                                    orderingSolutionSectionArrayList.set(j, sectionLeastPart);
                                    orderingSolutionSectionArrayList.add(sectionGreaterPart);
                                    broken = true;
                                    continue;
                                }
                                isMost = true;
                            }
                        }
                    }
                    if (broken) {
                        break;
                    }
                }
                if (broken) {
                    // reloop?
                    j--;
                    continue;
                }

                section.getUnassigned().forEach(alphabetRemaining::remove);
            }

            for (Byte c : alphabetRemaining) {
                //
            }


            /*ArrayList<String> currentOrdering = new ArrayList<>();
            for (OrderingSolutionSection section : constructingOrdering) {
                String sectionChars = section.toString();
                currentOrdering.add(sectionChars);
                for (Character c : sectionChars.toCharArray()) {
                    alphabetRemaining.remove(c);
                }
            }*/

            /*for (Character c : alphabetRemaining) {
                currentOrdering.add(String.valueOf(c));
            }
            ArrayList<Character> currentOrderingChars = asOrdering(currentOrdering);

            if (currentOrdering.size() <= 1 || ordering.totalOrderIsValid(currentOrderingChars)) {
                return currentOrderingChars;
            }
            for (int i = 0; i < 1000; i++) {
                ArrayList<Character> newOrdering = new ArrayList<>(currentOrderingChars);
                int a = random.nextInt(newOrdering.size());
                int b = a;
                while (b == a) {
                    b = random.nextInt(newOrdering.size());
                }

                if (random.nextBoolean()) {
                    Character temp = newOrdering.get(a);
                    newOrdering.set(a, newOrdering.get(b));
                    newOrdering.set(b, temp);
                } else {
                    char temp = newOrdering.remove(a);
                    newOrdering.add(b - (a < b? 1 : 0), temp);
                }
                currentOrderingChars = newOrdering;
                if (ordering.totalOrderIsValid(currentOrderingChars)) {
                    return currentOrderingChars;
                }
            }*/

            return null;
        }

        private ArrayList<Character> asOrdering(ArrayList<String> strings) {
            ArrayList<Character> output = new ArrayList<>();
            for (String s : strings) {
                for (Character c : s.toCharArray()) {
                    output.add(c);
                }
            }
            return output;
        }

        private int totalOrderingFitness(BitSet set, OrderingSolutionSection[] possibleSolutionCombinations) {
            int fitness = 0;

            HashSet<Byte> assignedCharacters = new HashSet<>();
            boolean duplicated = false;
            for (int i = set.nextSetBit(0); i >= 0; i = set.nextSetBit(i+1)) {
                OrderingSolutionSection solution = possibleSolutionCombinations[i];
                for (Byte c : solution.getOrdering()) {
                    if (assignedCharacters.contains(c)) {
                        fitness = -1;
                        duplicated = true;
                        break;
                    }
                    assignedCharacters.add(c);
                }
                if (duplicated) {
                    break;
                }
                fitness += solution.countTotalRuns();
            }

            return fitness;
        }

        private void doSectionMovement(PriorityQueue<_SectionWrapping> movementCandidacyLess,
                                       PriorityQueue<_SectionWrapping> movementCandidacyGreater,
                                       ArrayList<Character> totalOrdering, OrderingSection section, int pos1) {
            OrderingSection movementChoiceLess, movementChoiceGreater;
            if (!movementCandidacyLess.isEmpty()) {
                movementChoiceLess = movementCandidacyLess.remove().getSection();
                int pos0 = totalOrdering.indexOf(movementChoiceLess.fColChar);

                char movingChar = totalOrdering.remove(pos0);
                //System.err.println("L " + movingChar + (pos1 < totalOrdering.size() ? totalOrdering.get(pos1) : totalOrdering.get(pos1 - 1)) + ":" + pos0 + ":" + pos1);
                totalOrdering.add(pos1 - (pos0 < pos1 ? 1 : 0), movingChar);
                movementChoiceLess.resetMovementConsiderationsLess();
            }

            if (!movementCandidacyGreater.isEmpty()) {
                movementChoiceGreater = movementCandidacyGreater.remove().getSection();
                int pos0 = totalOrdering.indexOf(movementChoiceGreater.fColChar);

                //System.err.println("G " + totalOrdering.get(pos0) + totalOrdering.get(pos1) + ":" + pos0 + ":" + pos1);

                char movingChar = totalOrdering.remove(pos0);
                totalOrdering.add(pos1 + (pos0 > pos1 ? 1 : 0), movingChar);
                movementChoiceGreater.resetMovementConsiderationsGreater();
            }
        }
    }

    private static class BWTStringComparator implements Comparator<Integer> {
        private final WrappedString text;
        private final int length;
        private final _OrderingWrapper ordering;
        private static long compareCallCount = 0;

        public BWTStringComparator(WrappedString text, _OrderingWrapper ordering) {
            super();

            this.text = text;
            this.length = text.length();
            this.ordering = ordering;
        }

        @Override
        public int compare(Integer t0, Integer t1) {
            compareCallCount += 1;
            for (int i = 0; i < length; i++) {
                text.setOffset(t0);
                //Integer pos0 = ordering.indexOf(text.charAt(i));
                Byte c0 = text.charAt(i);
                text.setOffset(t1);
                //Integer pos1 = ordering.indexOf(text.charAt(i));
                Byte c1 = text.charAt(i);

                //int compare = pos0.compareTo(pos1);
                int compare = ordering.compare(c0, c1);
                if (compare != 0) {
                    return compare;
                }
            }

            return 0;
        }
    }

    public static int indexOf(Bytes text, Byte ch, int fromIndex) {
        int index = -1;
        for (int i = fromIndex; i < text.length(); i++) {
            if (text.get(i).equals(ch)) {
                index = i;
                break;
            }
        }

        return index;
    }

    @SuppressWarnings("unused")
    public static Result transform(Bytes text) {
        ArrayList<Byte> ordering = new ArrayList<>();
        for(Byte c : text) {
            if (!ordering.contains(c)) {
                ordering.add(c);
            }
        }
        Collections.sort(ordering);

        return transform(text, ordering);
    }

    public static class _OrderingWrapper implements Iterable<Byte> {
        private ArrayList<Byte> orderingList;
        private HashMap<Byte, Integer> orderingListOrderLookup;
        private final Ordering orderingPartial;

        public _OrderingWrapper(ArrayList<Byte> ordering) {
            orderingList = new ArrayList<>(ordering);
            orderingPartial = null;
        }

        public _OrderingWrapper(Ordering ordering) {
            orderingList = null;
            orderingPartial = ordering.clone();
        }

        public void addFirst(Byte first) {
            if (orderingList == null) {
                assert orderingPartial != null;
                ArrayList<Byte> chars = new ArrayList<>((Collection<? extends Byte>) orderingPartial.getAssignedCharacters());
                for (Byte c : chars) {
                    // the end marker < c
                    orderingPartial.assign(first, c);
                }
            } else {
                ArrayList<Byte> temp = new ArrayList<>();
                temp.add(first);
                temp.addAll(orderingList);
                orderingList = temp;
            }
        }

        public int compare(Byte c0, Byte c1) {
            if (c0.equals(c1)) {
                return 0;
            }
            if (orderingList == null) {
                assert orderingPartial != null;
                if (orderingPartial.isNotAssigned(c0, c1)) {
                    try {
                        orderingPartial.assign(c0, c1);
                    } catch (Exception e) {
                        //
                        e.printStackTrace();
                    }
                    //return c0.compareTo(c1);
                }
                return orderingPartial.compare(c0, c1);
            } else {
                if (orderingListOrderLookup == null) {
                    orderingListOrderLookup = new HashMap<>();
                    for (int i = 0; i < orderingList.size(); i++) {
                        orderingListOrderLookup.put(orderingList.get(i), i);
                    }
                }
                Integer pos0 = orderingListOrderLookup.get(c0);
                Integer pos1 = orderingListOrderLookup.get(c1);
                return pos0.compareTo(pos1);
            }
        }

        @Override
        public Iterator<Byte> iterator() {
            if (orderingList == null) {
                assert orderingPartial != null;
                return orderingPartial.getAssignedCharacters().iterator();
            } else {
                return orderingList.iterator();
            }
        }

        public boolean contains(Byte c) {
            if (orderingList == null) {
                assert orderingPartial != null;
                ArrayList<Byte> nodes = new ArrayList<>((Collection<? extends Byte>) orderingPartial.getAssignedCharacters());
                return nodes.contains(c);
            } else {
                return orderingList.contains(c);
            }
        }

        /**
         * Return the ordering list or null if the ordering initially used for the transform was not total
         * @return The total ordering or null
         */
        public ArrayList<Byte> getTotalOrdering() {
            if (orderingList == null) {
                return null;
            }
            return new ArrayList<>(orderingList);
        }

        public Ordering getPartialOrdering() {
            if (orderingPartial == null) {
                return null;
            }
            return orderingPartial;
        }

        public int size() {
            if (orderingList == null) {
                return orderingPartial.getGraphRepresentation().getSize();
            }
            return orderingList.size();
        }
    }

    public static Result transform(Bytes text, ArrayList<Byte> ordering) {
        return transform(text, ordering, EnumSet.noneOf(TransformOptions.class));
    }

    @SuppressWarnings("unused")
    public static Result transform(Bytes text, Ordering ordering) {
        char endMarker = '$';
        // if the ordering has space before $, and ascii alphabet ordering is used, then there will be problems!

        _OrderingWrapper wrappedOrdering = new _OrderingWrapper(ordering.flatten());
        while(wrappedOrdering.contains((byte) endMarker)) {
            if (endMarker == 255) {
                throw new IllegalArgumentException();
            }
            endMarker += 1;
        }
        wrappedOrdering.addFirst((byte) endMarker);

        return _transform(text, wrappedOrdering, (byte) endMarker, EnumSet.noneOf(TransformOptions.class));
    }

    public static Result transform(Bytes text, ArrayList<Byte> ordering, EnumSet<TransformOptions> options) {
        char endMarker = '$';
        // if the ordering has space before $, and ascii alphabet ordering is used, then there will be problems!

        _OrderingWrapper wrappedOrdering = new _OrderingWrapper(new ArrayList<>(ordering));

        while(wrappedOrdering.contains((byte) endMarker)) {
            if (endMarker == 255) {
                throw new IllegalArgumentException();
            }
            endMarker += 1;
        }
        wrappedOrdering.addFirst((byte) endMarker);

        return _transform(text, wrappedOrdering, (byte) endMarker, options);
    }

    private static Result _transform(Bytes text, _OrderingWrapper ordering, Byte endMarker, EnumSet<TransformOptions> options) {
        if (options.contains(TransformOptions.Naive)) {
            return _transformNaive(text, ordering, endMarker, options);
        }
        return _transformSais(text, ordering, endMarker, options);
    }

    private static Result _transformSais(Bytes text, _OrderingWrapper ordering, Byte endMarker, EnumSet<TransformOptions> options) {
        byte[] input = new byte[text.length() + 1];
        text.copyToArray(input, 0);
        input[input.length - 1] = endMarker;
        Bytes copiedBytes = null;
        if (options.contains(TransformOptions.StoreUntransformed)) {
            copiedBytes = new Bytes();
            copiedBytes.append(input);
        }

        HashMap<Byte, Byte> mapping = new HashMap<>();
        char c = 0;
        for (Byte b : ordering.getTotalOrdering()) {
            mapping.put(b, (byte) c);
            c++;
        }
        for (int i = 0; i < input.length; i++) {
            Byte b = input[i];
            input[i] = mapping.get(b);
        }

        int n = input.length;
        int[] SA = new int[n];

        Sais.suffixsort(input, SA, n);

        PartialSuffixArray partialSuffixArray = null;
        if (!options.contains(TransformOptions.NonReversable)) {
            // input is modified in the constructor
            partialSuffixArray = new PartialSuffixArray(SA, n, text, input, endMarker);
        } else {
            // if we do not store the SA, we must change the input array back here since it is done in the partial suffix constructor
            for (int i = 0; i < n; i++) {
                int pos = SA[i] - 1;
                if (pos < 0) {
                    pos = n + pos;
                }
                if (pos == n - 1) {
                    input[i] = endMarker;
                } else {
                    input[i] = text.get(pos);
                }
            }
        }

        Result result = new Result(new Bytes(input), endMarker, ordering, partialSuffixArray);
        if (options.contains(TransformOptions.StoreUntransformed)) {
            assert copiedBytes != null;
            result.setUntransformedText(new WrappedString(copiedBytes));
        }
        return result;
    }

    private static Result _transformNaive(Bytes text, _OrderingWrapper ordering, Byte endMarker, EnumSet<TransformOptions> options) {
        text = new Bytes(text);
        text.append(endMarker);

        WrappedString wrappedText = new WrappedString(text);

        int length = text.length();
        ArrayList<Integer> rotations = new ArrayList<>();

        for (int i = 0; i < length; i++) {
            rotations.add(i);
        }

        rotations.sort(new BWTStringComparator(wrappedText, ordering));

        byte[] colL = new byte[length];
        for (int i = 0; i < length; i++) {
            wrappedText.setOffset(rotations.get(i));
            colL[i] = wrappedText.charAt(wrappedText.getLength() - 1);
        }
        wrappedText.setOffset(0);

        PartialSuffixArray partialSuffixArray = null;
        if (!options.contains(TransformOptions.NonReversable)) {
            partialSuffixArray = new PartialSuffixArray(rotations);
        }

        assert partialSuffixArray != null;
        Result result = new Result(new Bytes(colL), endMarker, ordering, partialSuffixArray);
        if (options.contains(TransformOptions.StoreUntransformed)) {
            result.setUntransformedText(wrappedText);
        }
        return result;
    }

    @Deprecated
    public static Result transformIncremental(Bytes text, ArrayList<Byte> ordering) {
        char endMarker = '$';

        _OrderingWrapper wrappedOrdering = new _OrderingWrapper(new ArrayList<>(ordering));
        while(wrappedOrdering.contains((byte) endMarker)) {
            if (endMarker == 255) {
                throw new IllegalArgumentException();
            }
            endMarker += 1;
        }
        wrappedOrdering.addFirst((byte) endMarker);

        ArrayList<Integer> SA = new ArrayList<>();
        Bytes BWT = new Bytes(text.length());

        int n = 0;
        int k = 0;
        while(k < text.length()) {
            int i = k + 1;
            int j = k + 2;
            while(true){
                if(j == text.length() + 1 || wrappedOrdering.compare(text.get(j - 1), text.get(i - 1)) == 1) {
                    while(k<i){
                        _insert(text.slice(k,k + j - i), n, SA, BWT, (byte) endMarker, wrappedOrdering);
                        k = k + j - i;
                        n += 1;
                    }
                    break;
                }
                else {
                    if(wrappedOrdering.compare(text.get(j - 1), text.get(i - 1)) == 0)
                        i = k + 1;
                    else
                        i = i + 1;
                    j = j + 1;
                }
            }
        }

        PartialSuffixArray partialSuffixArray = new PartialSuffixArray(SA);
        return new Result(BWT, (byte) endMarker, wrappedOrdering, partialSuffixArray);
    }

    public static Result transformIncremental(ArrayList<Bytes> factors, ArrayList<Byte> ordering) {
        char endMarker = '$';

        _OrderingWrapper wrappedOrdering = new _OrderingWrapper(new ArrayList<>(ordering));
        while(wrappedOrdering.contains((byte) endMarker)) {
            if (endMarker == 255) {
                throw new IllegalArgumentException();
            }
            endMarker += 1;
        }
        wrappedOrdering.addFirst((byte) endMarker);

        // https://doi.org/10.1016/j.jda.2014.06.001

        ArrayList<Integer> SA = new ArrayList<>();
        Bytes BWT = new Bytes();
        int i = 0;
        for (Bytes factor : factors) {
            _insert(factor, i, SA, BWT, (byte) endMarker, wrappedOrdering);
            i++;
        }

        PartialSuffixArray partialSuffixArray = new PartialSuffixArray(SA);
        return new Result(BWT, (byte) endMarker, wrappedOrdering, partialSuffixArray);
    }

    private static void _insert(Bytes w, int i, ArrayList<Integer> SA,
                                Bytes BWT, byte endMarker, _OrderingWrapper ordering) {
        Bytes L = new Bytes(w);
        int len = L.length();
        int last = len - 1;
        L.append(endMarker);
        if (i == 0) {
            SA.add(0);
            BWT.append(L.get(len));
        }
        int Y = 0;
        SA.add(Y, last);
        Byte x = L.get(len - 1);
        BWT.append(Y, x);
        Byte prevSymb = x;
        int prevPos = Y;
        for (int j = len - 2; j >= 0; j--) {
            Y = _C(BWT, prevSymb, ordering) + _RANK(BWT, prevPos, prevSymb);
            SA.add(Y, j - 1);
            x = L.get(j);
            BWT.append(Y, x);
            prevSymb = x;
            prevPos = Y;
        }
    }

     /**
     * Count the number of symbols which are smaller than the given symbol in the text
     * @param BWT - The transformation
     * @param prevSymb - The symbol
     * @param ordering - The alphabet ordering
     * @return The count of symbols smaller than the given symbol in the text
     */
    private static int _C(Bytes BWT, Byte prevSymb, _OrderingWrapper ordering) {
        int count = 0;
        for (Byte b : BWT) {
            if (ordering.compare(b, prevSymb) < 0) {
                count += 1;
            }
        }
        return count;
    }

    /**
     * The (1 based) rank of the given symbol at the given position in the text
     * @param BWT - The transformation
     * @param prevPos - The position
     * @param prevSymb - The symbol
     * @return The (1 based) rank of the given symbol at the given position in the text
     */
    private static int _RANK(Bytes BWT, int prevPos, Byte prevSymb) {
        int tally = 0;
        for (int i = 0; i <= prevPos; i++) {
            if (BWT.get(i).equals(prevSymb)) {
                tally += 1;
            }
        }
        return tally;
    }

    /// TODO: optimise, use https://www.youtube.com/watch?v=kvVGj5V65io as described by langmead. Constant time lookup of ranks
    public static Bytes reverse(Result transformed) {
        int length = transformed.length();
        Bytes colFCopy = transformed.getColF();

        Bytes outputString = new Bytes(length);
        Byte searchChar = transformed.endMarker;
        int searchOccurrence = 0;
        for (int i = 0; i < length - 1; i++) {
            int indexF = findIthOccurrence(searchChar, searchOccurrence, colFCopy);
            Byte charL = transformed.transformedText.charAt(indexF);
            outputString.append(charL);
            searchChar = charL;
            searchOccurrence = countOccurrences(transformed.getTransformedText(), searchChar, indexF);
        }

        outputString.reverse();
        return outputString;
    }

    private static int countOccurrences(Bytes text, Byte ch, final int maxLen) {
        int count = 0;
        int index = -1;

        while (index != maxLen) {
            index = indexOf(text, ch, index + 1);
            if (index == -1) {
                break;
            }
            count += 1;
        }

        return count;
    }

    private static int findIthOccurrence(int ch, int occurrence, Bytes str) {
        int index;
        int i = 0;
        int from = 0;
        do {
            index = str.indexOf(ch, from);
            if (index == -1) {
                return -1;
            }
            i++;
            from = index + 1;
        } while (i < occurrence);

        return index;
    }

    public static class _RowIndexPairF implements Cloneable {
        protected int begin;
        protected int end;

        public _RowIndexPairF(HashMap<Byte, Integer> totalTally, _OrderingWrapper alphabet,
                              Byte c, _RankRangeColL rankRange, Byte endMarker) {
            int cumulative = 0;
            boolean found = false;
            for(Byte _c : alphabet) {
                if (Objects.equals(_c, endMarker)) {
                    if (c.equals(endMarker)) {
                        found = true;
                        break;
                    }
                    // we still need to count the row
                    cumulative += 1;
                    continue;
                }
                if (Objects.equals(_c, c)) {
                    found = true;
                    break;
                } else {
                    cumulative += totalTally.get(_c);
                }
            }
            if (!found) {
                throw new CharacterNotInAlphabetException("Character " + c + " not found in alphabet");
            }

            this.begin = cumulative + (rankRange == null? 0 : Math.max(0, rankRange.begin));
            int tally;
            if (c.equals(endMarker)) {
                tally = 1;
            } else {
                tally = totalTally.get(c);
            }
            this.end = this.begin + tally - 1 - (tally - 1 - (rankRange == null? tally - 1 : rankRange.end)) -
                    (rankRange == null? 0 : rankRange.begin);
        }

        @Override
        public BWT._RowIndexPairF clone() {
            BWT._RowIndexPairF clone = null;
            try {
                clone = (BWT._RowIndexPairF) super.clone();
            } catch (CloneNotSupportedException e) {
                e.printStackTrace();
            }

            assert clone != null;
            clone.begin = this.begin;
            clone.end = this.end;

            return clone;
        }
    }

    public static class _RankRangeColL {
        protected int begin;
        protected int end;

        public _RankRangeColL(int begin, int end) {
            this.begin = begin;
            this.end = end;
        }
    }

    public static class _TallyMatrixWrapper {
        private final HashMap<Integer, HashMap<Byte, Integer>> tallyMatrix;
        private final int checkpointDistance;
        private int maxTallyIndex = 0;
        private final Byte endMarker;

        public _TallyMatrixWrapper(int checkpointDistance, Result transformed) {
            this.checkpointDistance = checkpointDistance;
            this.tallyMatrix = new HashMap<>((int) (checkpointDistance * 1.4));
            this.endMarker = transformed.endMarker;

            int length = transformed.length();
            HashMap<Byte, Integer> currentTally = new HashMap<>();
            for (Byte c : transformed.getOrdering()) {
                if (Objects.equals(c, transformed.endMarker)) {
                    continue;
                }
                currentTally.put(c, 0);
            }

            for (int i = 0; i < length; i++) {
                Byte c = transformed.transformedText.charAt(i);
                if (!Objects.equals(c, transformed.endMarker)) {
                    currentTally.put(c, currentTally.get(c) + 1);
                }

                if (i % checkpointDistance == 0) {
                    this.put(i, new HashMap<>(currentTally));
                }
            }
            this.put(length - 1, new HashMap<>(currentTally)); // also store the very last row
        }

        private void put(int i, HashMap<Byte, Integer> clone) {
            tallyMatrix.put(i, clone);
            if (i > maxTallyIndex) {
                maxTallyIndex = i;
            }
        }

        @SuppressWarnings("unused")
        public int size() {
            return tallyMatrix.size();
        }

        @SuppressWarnings("unused")
        public HashMap<Byte, Integer> get(int i) {
            return tallyMatrix.get(i);
        }

        private int closestCheckpoint(int index) {
            // we checkpoint at 0, the last row, and every checkpointDistance number of rows
            int modDistance = index % this.checkpointDistance;
            if (modDistance == 0 || index == this.maxTallyIndex) {
                // don't need to check index == 0 because 0 % distance = 0
                return index;
            }

            int newIndex;
            if (modDistance <= this.checkpointDistance / 2) {
                // closer to the previous checkpoint
                newIndex = index - modDistance;
            } else {
                newIndex = index - modDistance + this.checkpointDistance;
            }

            if (newIndex < 0) {
                newIndex = 0;
            } else if (newIndex > this.maxTallyIndex) {
                newIndex = this.maxTallyIndex;
            }

            return newIndex;
        }

        private Integer getRank(Byte c, int index, Bytes transformedText) {
            if (c.equals(this.endMarker)) {
                return 0;
            }

            int closestCheckpoint = this.closestCheckpoint(index);
            if (closestCheckpoint == index) {
                return this.tallyMatrix.get(index).get(c) - 1;
            }

            int closestTally;
            try {
                closestTally = this.tallyMatrix.get(closestCheckpoint).get(c);
            } catch (Exception e) {
                return null;
            }
            int extra = 0;
            if (closestCheckpoint > index) {
                for(int i = closestCheckpoint; i > index; i--) {
                    extra += (Objects.equals(transformedText.get(i), c) ? 1 : 0);
                }

                return closestTally - extra - 1;
            } else {
                for(int i = closestCheckpoint + 1; i <= index; i++) {
                    extra += (Objects.equals(transformedText.get(i), c) ? 1 : 0);
                }

                return closestTally + extra - 1;
            }
        }

        public ArrayList<_RankRangeColL> getIndexLForRangeF(BWT._RowIndexPairF rangeF,
                                                            Byte c, Bytes transformedText) {
            // this won't always be a range so return a list of ranges
            ArrayList<_RankRangeColL> ranges = new ArrayList<>();

            /// TODO: improve using the tally matrix properly?
            boolean insideRange = false;
            boolean first = true;
            Integer prevRank = this.getRank(c, rangeF.begin, transformedText);
            int rangeBegin = 0;
            for (int i = rangeF.begin; i <= rangeF.end; i++) {
                Integer rankAtRow = this.getRank(c, i, transformedText);
                if (rankAtRow == null) {
                    // character must not be present in the text
                    return new ArrayList<>();
                }
                if (insideRange && rankAtRow.equals(prevRank) && !first) {
                    Integer rankBegin = this.getRank(c, rangeBegin, transformedText);
                    Integer rankEnd = this.getRank(c, i - 1, transformedText);
                    if (rankBegin == null || rankEnd == null) {
                        return null;
                    }
                    ranges.add(new _RankRangeColL(rankBegin, rankEnd));
                    insideRange = false;
                } else if (!rankAtRow.equals(prevRank) || (first && Objects.equals(transformedText.get(i), c))) {
                    prevRank = rankAtRow;
                    if (!insideRange) {
                        insideRange = true;
                        rangeBegin = i;
                    }
                }
                first = false;
            }
            if (insideRange) {
                //ranges.add(new _RankRangeColL(rangeBegin, rangeF.end));
                Integer rankBegin = this.getRank(c, rangeBegin, transformedText);
                Integer rankEnd = this.getRank(c, rangeF.end, transformedText);
                if (rankBegin == null || rankEnd == null) {
                    return null;
                }
                ranges.add(new _RankRangeColL(rankBegin, rankEnd));
            }

            return ranges;
        }

        public HashMap<Byte, Integer> last() {
            return this.tallyMatrix.get(this.maxTallyIndex);
        }

        @Override
        public boolean equals(Object o) {
            if (this == o) return true;
            if (o == null || getClass() != o.getClass()) return false;
            _TallyMatrixWrapper that = (_TallyMatrixWrapper) o;
            return checkpointDistance == that.checkpointDistance && maxTallyIndex == that.maxTallyIndex && tallyMatrix.equals(that.tallyMatrix) && endMarker.equals(that.endMarker);
        }

        @Override
        public int hashCode() {
            return Objects.hash(tallyMatrix, checkpointDistance, maxTallyIndex, endMarker);
        }
    }

    public static class QueryableBWT {
        public final Result transformed;
        private final BWT._TallyMatrixWrapper tallyMatrix;
        private final HashMap<Byte, Integer> totalTally;

        public int length() {
            return transformed.length();
        }

        public ArrayList<QueryResult> query(String pattern, QueryModifier partialSuffix) {
            return this.query(new Bytes(pattern.getBytes(StandardCharsets.UTF_8)), partialSuffix);
        }

        public enum QueryModifier {
            /**
             * Match a prefix of the pattern
             */
            PartialPrefix,
            /**
             * Match a suffix of the pattern
             */
            PartialSuffix,
            /**
             * Match the whole pattern
             */
            None,
            /**
             * Match the whole pattern and return the row indexes instead of the original indexes
             */
            ReturnRowIndexes
        }

        public QueryableBWT(Result transformed) {
            this.transformed = transformed;
            this.tallyMatrix = transformed.getTallyMatrix(); //new BWT.BWT._TallyMatrixWrapper(30, transformed);
            this.totalTally = this.tallyMatrix.last();
        }

        public static class QueryResult implements Comparable<QueryResult> {
            public int partialMatchLength;
            public Integer originalIndex;
            public Integer length;
            public QueryModifier partialMatchType;

            public QueryResult(Integer originalIndex, Integer length, QueryModifier partialMatchType) {
                this.originalIndex = originalIndex;
                this.length = length;
                this.partialMatchType = partialMatchType;
            }

            public boolean equals(Object o) {
                if (o instanceof Integer) {
                    return o.equals(this.originalIndex);
                } else if (o instanceof QueryResult) {
                    if (o == this) {
                        return true;
                    }
                    return this.originalIndex.equals(((QueryResult) o).originalIndex) &&
                            this.length.equals(((QueryResult) o).length) &&
                            this.partialMatchType == ((QueryResult) o).partialMatchType;
                }
                throw new UnsupportedOperationException();
            }

            @Override
            public int compareTo(QueryResult queryResult) {
                return this.originalIndex.compareTo(queryResult.originalIndex);
            }
        }

        @SuppressWarnings("unused")
        public ArrayList<QueryResult> query(Bytes pattern) {
            return query(pattern, QueryModifier.None);
        }

        public ArrayList<QueryResult> query(Bytes pattern, QueryModifier queryModifier) {
            ArrayList<BWT._RowIndexPairF> rowIndexesFList = new ArrayList<>();
            ArrayList<_RankRangeColL> rankRangeList = null;
            ArrayList<QueryResult> partialMatches = new ArrayList<>();
            Integer lastPartialPrefixIndex = null;
            for (int i = pattern.length() - 1; i >= 0; i-=1) {
                // find range in F containing the character
                // find L range containing the next character
                // repeat
                rowIndexesFList = new ArrayList<>();
                if (rankRangeList == null) {
                    try {
                        rowIndexesFList.add(new BWT._RowIndexPairF(totalTally, transformed.ordering,
                                pattern.get(i), null, transformed.endMarker));
                    } catch (CharacterNotInAlphabetException e) {
                        if (queryModifier == QueryModifier.PartialPrefix) {
                            lastPartialPrefixIndex = i;
                            continue;
                        }
                        return new ArrayList<>();
                    }
                } else {
                    if (rankRangeList.isEmpty()) {
                        if (queryModifier == QueryModifier.PartialPrefix) {
                            rankRangeList = null;
                            lastPartialPrefixIndex = i;
                            i += 1;
                            continue;
                        }
                        break;
                    }
                    for (_RankRangeColL rankRange : rankRangeList) {
                        rowIndexesFList.add(new BWT._RowIndexPairF(totalTally, transformed.ordering, pattern.get(i),
                                rankRange, transformed.endMarker));
                    }
                }
                if (i == 0) {
                    // we don't need to find the values in L after the last prefix search
                    break;
                }

                ArrayList<_RankRangeColL> nextRankRangeList = new ArrayList<>();
                for (BWT._RowIndexPairF rowIndexesF : rowIndexesFList) {
                    /*if (i - 1 < 0) {
                        throw new ArrayIndexOutOfBoundsException("Cannot continue query");
                    }*/
                    if (rowIndexesF.begin > rowIndexesF.end || rowIndexesF.begin >= this.transformed.length()) {
                        // the pattern must not be present in the bwt
                        continue;
                    }
                    ArrayList<_RankRangeColL> newRankRangeList = tallyMatrix.getIndexLForRangeF(rowIndexesF,
                            pattern.get(i - 1), transformed.transformedText.getOriginalText());
                    assert newRankRangeList != null;
                    if (newRankRangeList.size() != 0) {
                        // if we actually found some matches
                        nextRankRangeList.addAll(newRankRangeList);
                        if (queryModifier == QueryModifier.PartialPrefix && lastPartialPrefixIndex != null) {
                            ArrayList<BWT._RowIndexPairF> _tempPartialMatches = new ArrayList<>();
                            _tempPartialMatches.add(rowIndexesF);
                            /// TODO: this is expensive!
                            ArrayList<QueryResult> originalPositions = this.getOriginalTextPositions(_tempPartialMatches,
                                    transformed, pattern.length(), queryModifier);
                            for(QueryResult result : originalPositions) {
                                if (result.originalIndex + (i - lastPartialPrefixIndex) + 1 == transformed.length() - 1) {
                                    /// TODO: there should not be duplicate entries!
                                    if (!partialMatches.contains(result)) {
                                        result.partialMatchLength = transformed.length() - 1 - result.originalIndex;
                                        partialMatches.add(result);
                                    }
                                }
                            }
                        }
                    }
                    if (queryModifier == QueryModifier.PartialSuffix) {
                        // this might not be the correct position to put this if clause
                        // need to get the length of the previously queried query string match and see if this
                        // actually ends at the beginning of the text, search L -> F mapping?
                        // Also need to probably still continue on with searching in the case that the pattern
                        // has repetitions in it

                        // a partial match is only a suffix if the matched part of the pattern leaves us with
                        // the original text position of 0
                        ArrayList<BWT._RowIndexPairF> _tempPartialMatches = new ArrayList<>();
                        _tempPartialMatches.add(rowIndexesF);
                        /// TODO: this is expensive!
                        ArrayList<QueryResult> originalPositions = this.getOriginalTextPositions(_tempPartialMatches,
                                transformed, pattern.length(), queryModifier);
                        int matchLength = pattern.length() - i;
                        for(QueryResult result : originalPositions) {
                            if (result.originalIndex == 0) {
                                result.partialMatchLength = matchLength;
                                partialMatches.add(result);
                            }
                        }
                        // there may be more matches in the case where the pattern has repetitions, eg:
                        // pattern: xxyyyy, text: yyyyyyyy
                        // the pattern may match at more than one position in the text and still be a partial suffix
                    }
                }
                rankRangeList = nextRankRangeList;
            }

            switch (queryModifier) {
                case PartialPrefix:
                    ArrayList<QueryResult> returnResults = this.getOriginalTextPositions(rowIndexesFList,
                            transformed, pattern.length(), queryModifier);
                    for (QueryResult result : returnResults) {
                        result.partialMatchLength = transformed.length() - 1 - result.originalIndex;
                    }
                    partialMatches.addAll(returnResults);
                    return partialMatches;
                case PartialSuffix:
                    return partialMatches;
                case ReturnRowIndexes:
                    return this.getTransformRowIndexes(rowIndexesFList, pattern.length(), queryModifier);
                case None:
                default:
                    // rankRangeList will always have our longest matches
                    return this.getOriginalTextPositions(rowIndexesFList, transformed, pattern.length(), queryModifier);
            }
        }

        private ArrayList<QueryResult> getOriginalTextPositions(ArrayList<BWT._RowIndexPairF> lastIndexListF,
                                                                Result transformed, Integer patternLength, QueryModifier queryModifier) {
            ArrayList<QueryResult> originalPositions = new ArrayList<>();

            for (BWT._RowIndexPairF rowIndexPairF : lastIndexListF) {
                if (rowIndexPairF.begin > rowIndexPairF.end || rowIndexPairF.begin >= this.transformed.length()) {
                    // the pattern must not be present in the bwt
                    continue;
                }
                for (int i = rowIndexPairF.begin; i <= rowIndexPairF.end; i++) {
                    originalPositions.add(new QueryResult(transformed.partialSuffixArray.get(i), patternLength, queryModifier));
                }
            }

            return originalPositions;
        }

        private ArrayList<QueryResult> getTransformRowIndexes(ArrayList<BWT._RowIndexPairF> lastIndexListF,
                                                              Integer patternLength, QueryModifier queryModifier) {
            ArrayList<QueryResult> originalPositions = new ArrayList<>();

            for (BWT._RowIndexPairF rowIndexPairF : lastIndexListF) {
                if (rowIndexPairF.begin > rowIndexPairF.end || rowIndexPairF.begin >= this.transformed.length()) {
                    // the pattern must not be present in the bwt
                    continue;
                }
                for (int i = rowIndexPairF.begin; i <= rowIndexPairF.end; i++) {
                    originalPositions.add(new QueryResult(i, patternLength, queryModifier));
                }
            }

            return originalPositions;
        }
    }
}
