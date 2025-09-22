import java.util.*;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.function.Function;

public class LocalSearch {
    private ArrayList<Byte> beginningOrdering = null;
    private boolean allowOutput = true;
    private Long timerStart = null;
    private Double maxRuntime = null;
    private Integer stepLimit = 10_000_000;
    private boolean bzipFitness = false;

    public LocalSearch(ArrayList<Byte> beginningOrdering) {
        this.beginningOrdering = beginningOrdering;
    }

    private static int fitness(ArrayList<Byte> ordering, Bytes text) {
        return Fitness.fitnessRLE(BWT.transform(text, ordering, EnumSet.of(BWT.TransformOptions.NonReversable)));
    }

    public void noOutput() {
        this.allowOutput = false;
    }

    public void timeLimit(long timerStart, double maxRuntime) {
        this.timerStart = timerStart;
        this.maxRuntime = maxRuntime;
    }

    public void limitSearchSteps(int stepLimit) {
        this.stepLimit = stepLimit;
    }

    public void setBzipFitnessOnly() {
        this.bzipFitness = true;
    }

    public static class Result {
        ArrayList<Byte> ordering;
        int nonImprovements;
        int fitness;
        boolean hasImproved;

        public Result(ArrayList<Byte> ordering, int nonImprovements, int fitness) {
            this(ordering, nonImprovements, fitness, true);
        }

        public Result(ArrayList<Byte> ordering, int nonImprovements, int fitness, boolean hasImproved) {
            this.ordering = ordering;
            this.nonImprovements = nonImprovements;
            this.fitness = fitness;
            this.hasImproved = hasImproved;
        }
    }

    public static class RunResult {
        private final ArrayList<Result> improvements;
        public final int nonImprovements;
        public final int totalSteps;
        public final long timerEnd;
        public final long timerStart;

        public RunResult(ArrayList<Result> improvements, int nonImprovements, int totalSteps, long timerStart, long timerEnd) {
            this.improvements = improvements;
            this.nonImprovements = nonImprovements;
            this.totalSteps = totalSteps;
            this.timerStart = timerStart;
            this.timerEnd = timerEnd;
        }

        public ArrayList<Result> getImprovements() {
            return this.improvements;
        }

        public Result getLastImprovement() {
            return this.improvements.get(this.improvements.size() - 1);
        }
    }

    private static class LocalSearchRunnable implements Runnable, Comparable<LocalSearchRunnable> {
        private final Bytes text;
        private final ArrayList<Byte> neighbour;
        public int neighbourFitness;
        public boolean completed = false;
        private final int seq;
        private Future<?> future;
        private boolean bzipFitnessOnly = false;

        public LocalSearchRunnable(Bytes text, ArrayList<Byte> neighbour, int seq, boolean bzipFitnessOnly) {
            this.text = text;
            this.neighbour = neighbour;
            this.seq = seq;
            this.bzipFitnessOnly = bzipFitnessOnly;
        }

        @Override
        public void run() {
            if (this.bzipFitnessOnly) {
                neighbourFitness = Fitness.fitnessBzip(text, neighbour);
            } else {
                neighbourFitness = fitness(neighbour, text);
            }
            completed = true;
        }

        @Override
        public int compareTo(LocalSearchRunnable other) {
            return Integer.compare(this.seq, other.seq);
        }

        public void setFuture(Future<?> future) {
            this.future = future;
        }

        public void futureWait() throws InterruptedException {
            future.wait();
        }

        public void futureGet() throws ExecutionException, InterruptedException {
            future.get();
        }
    }

    public RunResult run(Bytes text, boolean FDAOnly, int threadCount) {
        return this.run(text, FDAOnly, threadCount, false, 0, false, false, 10, false, false, false, -1, false, false, false, false, null, -1);
    }

    public RunResult run(Bytes text, boolean FDAOnly, int threadCount, boolean includeInsertion,
                         int maxInsertionMovement, boolean randomiseNeighbourOrderInLocalSearch,
                         boolean localSearchTakeFirstReturnedValue, int localSearchIterationCount,
                         boolean localSearchExcludeExtras, boolean excludeSwapLocalSearch,
                         boolean runCrossover, double maxRuntimeNs, boolean reverseNeighbourOrderInLocalSearch,
                         boolean retainUnsuccessfulOrderingsInOutput, boolean firstAppearanceOnly,
                         boolean reverseSwapInsertNeighbourCheckOrder, ArrayList<String> allowedExtraOrderings,
                         int localSearchMaxSteps) {
        if (localSearchMaxSteps > 0) {
            this.stepLimit = localSearchMaxSteps;
        }

        LinkedHashSet<Byte> alphabetSet = new LinkedHashSet<>();
        for (Byte c : text) {
            alphabetSet.add(c);
        }
        ArrayList<Byte> alphabet = new ArrayList<>(alphabetSet);
        List<Function<ArrayList<Byte>, ArrayList<ArrayList<Byte>>>> neighbourFunctions = new ArrayList<>();
        if (reverseSwapInsertNeighbourCheckOrder) {
            if (includeInsertion) {
                for (int i = 1; i <= maxInsertionMovement; i++) {
                    int finalI = i;
                    neighbourFunctions.add(x -> insertionNeighbours(x, finalI));
                }
            }
            if (!excludeSwapLocalSearch) {
                neighbourFunctions.add(this::swapNeighbours);
            }
        } else {
            if (!excludeSwapLocalSearch) {
                neighbourFunctions.add(this::swapNeighbours);
            }
            if (includeInsertion) {
                for (int i = 1; i <= maxInsertionMovement; i++) {
                    int finalI = i;
                    neighbourFunctions.add(x -> insertionNeighbours(x, finalI));
                }
            }
        }

        HashMap<String, ArrayList<Byte>> extraOrderings = new HashMap<>();

        ArrayList<Byte> firstAppearance = new ArrayList<>(alphabetSet);
        if (firstAppearanceOnly) {
            this.beginningOrdering = firstAppearance;
        }
        extraOrderings.put("First appearance", firstAppearance);

        boolean allowRunFDA = true;
        if (!firstAppearanceOnly) {
            ArrayList<Byte> vFirst = new ArrayList<>(alphabet);
            char[] vowels = new char[]{'a', 'e', 'i', 'o', 'u', 'A', 'E', 'I', 'O', 'U'};
            int vowelIndex = 0;
            for (char c : vowels) {
                vFirst.remove(Byte.valueOf((byte) c));
                vFirst.add(vowelIndex++, (byte) c);
            }
            extraOrderings.put("Vowels first", vFirst);

            // the chapin tate ordering moves some characters to the beginning
            // the lookup table is original char -> new position in the alphabet
            int[] chapinTateOrderLookupTableInts = new int[]{
                    0, 1, 2, 3, 4, 5, 6, 7, 8, 9,
                    10, 11, 12, 13, 14, 15, 16, 17, 18, 19,
                    20, 21, 22, 23, 24, 25, 26, 27, 28, 29,
                    30, 31, 32, 64, 34, 35, 36, 37, 38, 39,    /* move ! next to ? */
                    40, 41, 42, 43, 45, 44, 46, 47, 48, 49,    /* +,-.  to  +-,.  */
                    50, 51, 52, 53, 54, 55, 56, 57, 58, 59,
                    60, 61, 62, 63, 33, 65, 70, 71, 72, 66,    /*   AEIOUBCDGF   */
                    74, 73, 75, 67, 83, 84, 77, 79, 80, 68,    /*   HRLSMNPQJKTWVXYZ*/
                    81, 82, 76, 78, 85, 69, 87, 86, 88, 89,
                    90, 91, 92, 93, 94, 95, 96, 97, 102, 103,
                    104, 98, 106, 105, 107, 99, 115, 116, 109, 111,
                    112, 100, 113, 114, 108, 110, 117, 101, 119, 118,
                    120, 121, 122, 123, 124, 125, 126, 127, 128, 129,
                    130, 131, 132, 133, 134, 135, 136, 137, 138, 139,
                    140, 141, 142, 143, 144, 145, 146, 147, 148, 149,
                    150, 151, 152, 153, 154, 155, 156, 157, 158, 159,
                    160, 161, 162, 163, 164, 165, 166, 167, 168, 169,
                    170, 171, 172, 173, 174, 175, 176, 177, 178, 179,
                    180, 181, 182, 183, 184, 185, 186, 187, 188, 189,
                    190, 191, 192, 193, 194, 195, 196, 197, 198, 199,
                    200, 201, 202, 203, 204, 205, 206, 207, 208, 209,
                    210, 211, 212, 213, 214, 215, 216, 217, 218, 219,
                    220, 221, 222, 223, 224, 225, 226, 227, 228, 229,
                    230, 231, 232, 233, 234, 235, 236, 237, 238, 239,
                    240, 241, 242, 243, 244, 245, 246, 247, 248, 249,
                    250, 251, 252, 253, 254, 255
            };
            int[] reverseChapinTateOrderLookupTableInts = new int[chapinTateOrderLookupTableInts.length];
            for (int i = 0; i < chapinTateOrderLookupTableInts.length; i++) {
                reverseChapinTateOrderLookupTableInts[chapinTateOrderLookupTableInts[i]] = i;
            }
            ArrayList<Byte> inverseChapinTateOrder = new ArrayList<>(alphabetSet);
            inverseChapinTateOrder.sort((t0, t1) -> {
                int index0 = Byte.toUnsignedInt(t0);
                int index1 = Byte.toUnsignedInt(t1);
                return Integer.compareUnsigned(reverseChapinTateOrderLookupTableInts[index0],
                        reverseChapinTateOrderLookupTableInts[index1]);
            });
            extraOrderings.put("InverseChapinTate", inverseChapinTateOrder);

            ArrayList<Byte> chapinTateOrder = new ArrayList<>(alphabet);
            chapinTateOrder.sort((t0, t1) -> {
                int index0 = Byte.toUnsignedInt(t0);
                int index1 = Byte.toUnsignedInt(t1);
                return Integer.compareUnsigned(chapinTateOrderLookupTableInts[index0],
                        chapinTateOrderLookupTableInts[index1]);
            });
            extraOrderings.put("ChapinTate", chapinTateOrder);

            HashMap<Byte, Integer> frequency = new HashMap<>();
            for (Byte b : text) {
                if (!frequency.containsKey(b)) {
                    frequency.put(b, 0);
                }
                frequency.put(b, frequency.get(b) + 1);
            }
            ArrayList<Byte> leastFirst = new ArrayList<>(alphabetSet);
            leastFirst.sort(Comparator.comparing(frequency::get));
            extraOrderings.put("Least frequency first", leastFirst);
            ArrayList<Byte> mostFirst = new ArrayList<>(alphabetSet);
            mostFirst.sort((t0, t1) -> frequency.get(t1).compareTo(frequency.get(t0)));
            extraOrderings.put("Most frequency first", mostFirst);

            ArrayList<Byte> asciiOrdering = new ArrayList<>(leastFirst);
            Collections.sort(asciiOrdering);
            extraOrderings.put("Roman alphabet", asciiOrdering);

            if (allowedExtraOrderings != null) {
                HashMap<String, ArrayList<Byte>> oldExtraOrderings = extraOrderings;
                extraOrderings = new HashMap<>();
                allowRunFDA = false;
                for (String orderingName : allowedExtraOrderings) {
                    if (oldExtraOrderings.containsKey(orderingName)) {
                        if (orderingName.equals("FDA")) {
                            allowRunFDA = true;
                        } else {
                            extraOrderings.put(orderingName, oldExtraOrderings.get(orderingName));
                        }
                        System.err.println("Allowing ordering " + orderingName);
                    } else {
                        System.err.println("Missing ordering " + orderingName);
                    }
                }
            }
        }

        ArrayList<String> extraOrderingsKeys = new ArrayList<>(extraOrderings.keySet());

        ArrayList<ArrayList<Byte>> randomAlphabetOrderings = new ArrayList<>();
        for (int i = 0; i < localSearchIterationCount; i++) {
            ArrayList<Byte> currentAlphabet = new ArrayList<>(alphabet);
            Collections.shuffle(currentAlphabet, RandomHelper.get());
            randomAlphabetOrderings.add(currentAlphabet);
        }

        RunResult result = null;
        boolean singleOrdering = (beginningOrdering != null);
        if (singleOrdering) {
            result = _runLoopExecutor(text, 0, alphabet, neighbourFunctions, threadCount, beginningOrdering,
                    extraOrderings, extraOrderingsKeys, localSearchIterationCount, randomiseNeighbourOrderInLocalSearch,
                    reverseNeighbourOrderInLocalSearch, retainUnsuccessfulOrderingsInOutput, randomAlphabetOrderings);
            if (allowOutput) {
                System.out.println("Run " + Bytes.byteToRepresentableHex(beginningOrdering));
                for (Iterator<Result> iterator = result.improvements.iterator(); iterator.hasNext(); ) {
                    Result improvement = iterator.next();
                    if (improvement.nonImprovements > 0) {
                        System.out.printf("* %d%n", improvement.nonImprovements);
                    }
                    System.out.println(Bytes.byteArrayToRepresentableHex(improvement.ordering) + ": " + improvement.fitness);
                    if (!iterator.hasNext() && result.nonImprovements > 0) {
                        System.out.printf("* %d%n", result.nonImprovements);
                    }
                }
                System.out.printf("Total %d steps, %dns%n", result.totalSteps, result.timerEnd - result.timerStart);
            }
        } else {
            //ArrayList<ArrayList<Byte>> population = new ArrayList<>();

            long timerStart = System.nanoTime();
            int maxIterations = (FDAOnly ? localSearchIterationCount + 1 : localSearchIterationCount + 1 + extraOrderings.size());
            for (int i = (FDAOnly ? localSearchIterationCount : 0); i < maxIterations || maxRuntimeNs > 0; i++) {
                result = _runLoopExecutor(text, i, alphabet, neighbourFunctions, threadCount, beginningOrdering,
                        extraOrderings, extraOrderingsKeys, localSearchIterationCount,
                        randomiseNeighbourOrderInLocalSearch, reverseNeighbourOrderInLocalSearch,
                        retainUnsuccessfulOrderingsInOutput, randomAlphabetOrderings);

                if (i == localSearchIterationCount) {
                    if (!allowRunFDA) {
                        System.err.println("Skipping FDA");
                        continue;
                    }
                    System.out.println("Run FDA start");
                } else if (i > localSearchIterationCount && i - localSearchIterationCount - 1 < extraOrderings.size()) {
                    String key = extraOrderingsKeys.get(i - localSearchIterationCount - 1);
                    System.out.println("Run " + key + ": " + Bytes.byteToRepresentableHex(extraOrderings.get(key)));
                } else {
                    System.out.println("Run " + i);
                }
                printImprovements(threadCount, result);

                /*if (runCrossover) {
                    population.add(result.getLastImprovement().ordering);
                }*/

                if (maxRuntimeNs > 0) {
                    long timerNow = System.nanoTime();
                    if (timerNow - timerStart > maxRuntimeNs) {
                        break;
                    }
                }
            }

            /*if (runCrossover) {
                System.out.println("Begin Crossover");
                class _ParentSet {
                    public final ArrayList<Byte> a;
                    public final ArrayList<Byte> b;

                    public _ParentSet(ArrayList<Byte> a, ArrayList<Byte> b) {
                        this.a = a;
                        this.b = b;
                    }
                }

                Crossover<Byte> crossover = new CrossoverCycle<>();
                for (int i = 0; i < 10; i++) {
                    HashMap<ArrayList<Byte>, _ParentSet> parents = new HashMap<>();
                    ArrayList<ArrayList<Byte>> newPopulation = new ArrayList<>();
                    for (int j = 0; j < population.size(); j++) {
                        for (int k = 0; k < population.size(); k++) {
                            if (j == k) {
                                continue;
                            }
                            ArrayList<ArrayList<Byte>> newIndividuals = crossover.crossover(population.get(j), population.get(k));
                            for (ArrayList<Byte> individual : newIndividuals) {
                                parents.put(individual, new _ParentSet(population.get(j), population.get(k)));
                            }
                            newPopulation.addAll(newIndividuals);
                        }
                    }
                    population = newPopulation;

                    newPopulation = new ArrayList<>();
                    for (int j = 0; j < population.size(); j++) {
                        result = _runLoopExecutor(text, 0, alphabet, neighbourFunctions, threadCount, population.get(j),
                                extraOrderings, extraOrderingsKeys, localSearchIterationCount,
                                randomiseNeighbourOrderInLocalSearch, reverseNeighbourOrderInLocalSearch,
                                retainUnsuccessfulOrderingsInOutput, randomAlphabetOrderings);
                        Result improvement = result.getLastImprovement();
                        int currentFitness;
                        if (bzipFitness) {
                            currentFitness = Fitness.fitnessBzip(text, population.get(j));
                        } else {
                            currentFitness = fitness(population.get(j), text);
                        }
                        if (improvement.fitness < currentFitness) {
                            newPopulation.add(improvement.ordering);
                            System.out.println("Crossover " + j + ": " + Bytes.byteToRepresentableHex(improvement.ordering));
                            System.out.println("Crossover type " + crossover.getClass().getSimpleName());
                            _ParentSet runParent = parents.get(population.get(j));
                            System.out.println("Parent1 " + Bytes.byteToRepresentableHex(runParent.a));
                            System.out.println("Parent2 " + Bytes.byteToRepresentableHex(runParent.b));
                            printImprovements(threadCount, result);
                        }
                    }
                    population = newPopulation;
                    if (population.size() <= 1) {
                        break;
                    }
                }

                System.out.println("Ended Crossover");
                System.out.println("Population:");
                for (ArrayList<Byte> ordering : population) {
                    int fitness = 0;
                    if (bzipFitness) {
                        fitness = Fitness.fitnessBzip(text, ordering);
                    } else {
                        fitness = fitness(ordering, text);
                    }
                    System.out.println(Bytes.byteArrayToRepresentableHex(ordering) + ": " + fitness);
                }
            }*/
        }

        return result;
    }

    private void printImprovements(int threadCount, RunResult result) {
        for (Iterator<Result> iterator = result.improvements.iterator(); iterator.hasNext(); ) {
            Result improvement = iterator.next();
            if (improvement.nonImprovements > 0) {
                System.out.printf("* %d%n", improvement.nonImprovements);
            }
            if (improvement.hasImproved) {
                System.out.println(Bytes.byteArrayToRepresentableHex(improvement.ordering) + ": " + improvement.fitness);
            } else {
                if (improvement.nonImprovements > 0) {
                    throw new IllegalStateException();
                }
                System.out.printf("# %s%n", Bytes.byteArrayToRepresentableHex(improvement.ordering) + ": " + improvement.fitness);
            }
            if (!iterator.hasNext() && result.nonImprovements > 0) {
                System.out.printf("* %d%n", result.nonImprovements);
            }
        }
        System.out.printf("Total %d steps, %dns, %d threads%n", result.totalSteps, result.timerEnd - result.timerStart, threadCount);
    }

    private RunResult _runLoopExecutor(Bytes text, int i, ArrayList<Byte> alphabet,
                                       List<Function<ArrayList<Byte>, ArrayList<ArrayList<Byte>>>> neighbourFunctions,
                                       int threadCount, ArrayList<Byte> beginningOrdering,
                                       HashMap<String, ArrayList<Byte>> extraOrderings,
                                       ArrayList<String> extraOrderingsKeys, int localSearchIterationCount,
                                       boolean randomiseNeighbourOrderInLocalSearch,
                                       boolean reverseNeighbourOrderInLocalSearch,
                                       boolean retainUnsuccessfulOrderingsInOutput,
                                       ArrayList<ArrayList<Byte>> randomAlphabetOrderings) {
        long timerStart = System.nanoTime();
        ArrayList<Byte> currentAlphabet;
        if (beginningOrdering != null) {
            currentAlphabet = beginningOrdering;
        } else {
            if (i == localSearchIterationCount) {
                currentAlphabet = FlexiDuval.factor(text).getOrdering().flatten();
            } else if (i > localSearchIterationCount && i - localSearchIterationCount - 1 < extraOrderings.size()) {
                currentAlphabet = extraOrderings.get(extraOrderingsKeys.get(i - localSearchIterationCount - 1));
            } else {
                currentAlphabet = randomAlphabetOrderings.get(i);
            }
        }
        int initialFitness;
        if (bzipFitness) {
            initialFitness = Fitness.fitnessBzip(text, currentAlphabet);
        } else {
            initialFitness = fitness(currentAlphabet, text);
        }
        ArrayList<Result> improvements = new ArrayList<>();
        improvements.add(new Result(currentAlphabet, 0, initialFitness));

        int totalSteps = 0;
        HashSet<String> checked = new HashSet<>();
        int checkedCount = 0;
        int nonImprovements = 0;
        PriorityQueue<LocalSearchRunnable> jobs = new PriorityQueue<>();
        boolean stopRunning = false;
        while (checkedCount <= neighbourFunctions.size()) {
            if (stopRunning) {
                break;
            }
            nonImprovements = 0;
            for (Function<ArrayList<Byte>, ArrayList<ArrayList<Byte>>> function : neighbourFunctions) {
                if (stopRunning) {
                    break;
                }
                boolean improved = false;
                Integer fitness = null;
                while (fitness == null || improved) {
                    if (this.maxRuntime != null && this.maxRuntime > 0) {
                        if (System.nanoTime() - this.timerStart > this.maxRuntime || (stepLimit != null && totalSteps >= stepLimit)) {
                            stopRunning = true;
                            break;
                        }
                    }
                    if (stepLimit != null && totalSteps >= stepLimit) {
                        stopRunning = true;
                        break;
                    }

                    improved = false;
                    if (this.bzipFitness) {
                        fitness = Fitness.fitnessBzip(text, currentAlphabet);
                    } else {
                        fitness = fitness(currentAlphabet, text);
                    }

                    jobs.clear();
                    ThreadPoolExecutor pool = (ThreadPoolExecutor) Executors.newFixedThreadPool(threadCount);
                    ArrayList<ArrayList<Byte>> neighbours = function.apply(currentAlphabet);
                    if (randomiseNeighbourOrderInLocalSearch) {
                        Collections.shuffle(neighbours, RandomHelper.get());
                    } else if (reverseNeighbourOrderInLocalSearch) {
                        Collections.reverse(neighbours);
                    }
                    for (int neighbourI = 0; neighbourI < neighbours.size(); neighbourI++) {
                        ArrayList<Byte> neighbour = neighbours.get(neighbourI);
                        if (checked.contains(neighbour.toString())) {
                            continue;
                        }

                        LocalSearchRunnable job = new LocalSearchRunnable(text, neighbour, neighbourI, this.bzipFitness);
                        job.setFuture(pool.submit(job));
                        jobs.add(job);
                    }

                    // we need to wait for jobs to finish and check them in the order submitted
                    // since we would normally check fitness L -> R without threading
                    while (true) {
                        if (jobs.isEmpty()) {
                            break;
                        }
                        if (this.maxRuntime != null && this.maxRuntime > 0) {
                            if (System.nanoTime() - this.timerStart > this.maxRuntime) {
                                stopRunning = true;
                                break;
                            }
                        }
                        if (stepLimit != null && totalSteps >= stepLimit) {
                            stopRunning = true;
                            break;
                        }
                        assert jobs.peek() != null;
                        try {
                            jobs.peek().futureGet();
                        } catch (ExecutionException | InterruptedException e) {
                            e.printStackTrace();
                        }
                        assert jobs.peek() != null;
                        if (jobs.peek().completed) {
                            LocalSearchRunnable job = jobs.remove();
                            totalSteps += 1;
                            checked.add(job.neighbour.toString());
                            if (job.neighbourFitness < fitness) {
                                currentAlphabet = job.neighbour;
                                improved = true;
                                checkedCount = 0;
                                improvements.add(new Result(currentAlphabet, nonImprovements, job.neighbourFitness));
                                nonImprovements = 0;
                                break;
                            } else if (retainUnsuccessfulOrderingsInOutput) {
                                improvements.add(new Result(job.neighbour, 0, job.neighbourFitness, false));
                            }
                            nonImprovements += 1;
                        }
                    }
                    pool.shutdownNow();
                    System.gc();
                }

                checkedCount += 1;
            }
        }
        long timerEnd = System.nanoTime();
        //improvements.add(new Result(null, nonImprovements));

        return new RunResult(improvements, nonImprovements, totalSteps, timerStart, timerEnd);
    }

    private ArrayList<ArrayList<Byte>> swapNeighbours(ArrayList<Byte> currentAlphabet) {
        ArrayList<ArrayList<Byte>> neighbours = new ArrayList<>();

        for (int i = 0; i < currentAlphabet.size(); i++) {
            for (int j = i + 1; j < currentAlphabet.size(); j++) {
                ArrayList<Byte> cloned = new ArrayList<>(currentAlphabet);
                Byte temp = cloned.get(i);
                cloned.set(i, cloned.get(j));
                cloned.set(j, temp);
                neighbours.add(cloned);
            }
        }

        return neighbours;
    }

    private ArrayList<ArrayList<Byte>> swapDoubleNeighbours(ArrayList<Byte> currentAlphabet) {
        HashSet<ArrayList<Byte>> neighbours = new HashSet<>();

        for (ArrayList<Byte> neighbour : swapNeighbours(currentAlphabet)) {
            neighbours.addAll(swapNeighbours(neighbour));
        }

        return new ArrayList<>(neighbours);
    }

    private ArrayList<ArrayList<Byte>> insertionNeighbours(ArrayList<Byte> currentAlphabet, int movementSize) {
        ArrayList<ArrayList<Byte>> neighbours = new ArrayList<>();

        for (int i = 0; i + movementSize - 1 < currentAlphabet.size(); i += 1) {
            for (int j = 0; j < currentAlphabet.size(); j += 1) {
                if (j >= i && j <= i + (movementSize - 1)) {
                    continue;
                }

                ArrayList<Byte> cloned = new ArrayList<>(currentAlphabet);
                ArrayList<Byte> temp = new ArrayList<>();
                for (int k = movementSize - 1; k >= 0; k--) {
                    try {
                        temp.add(0, cloned.remove(i + k));
                    } catch (Exception e) {
                        e.printStackTrace();
                    }
                }

                for (int k = 0; k < movementSize; k++) {
                    try {
                        int index;
                        if (i < j) {
                            index = j - movementSize + 1 + k;
                        } else {
                            index = j + 1 + k;
                        }
                        cloned.add(index, temp.get(k));
                    } catch (Exception e) {
                        System.out.println(i + " " + j + " " + k + " " + movementSize + " " + temp + " " + cloned);
                        e.printStackTrace();
                    }
                }

                neighbours.add(cloned);
            }
        }

        return neighbours;
    }
}
