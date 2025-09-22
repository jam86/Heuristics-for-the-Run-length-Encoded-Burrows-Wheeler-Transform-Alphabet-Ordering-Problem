import org.apache.commons.graph.DirectedGraph;
import org.apache.commons.graph.model.DirectedMutableGraph;
import org.json.JSONObject;

import java.util.*;
import java.util.function.Function;

public class MinimizerEA {
    private final Bytes text;
    private final Ordering initialPartialOrdering;
    private final Random random = RandomHelper.get();
    private final long maxRuntime;
    private ArrayList<String> bestOrderOverTime = null;
    private ArrayList<Integer> bestFitnessOverTime = null;
    private ArrayList<String> populationOverTime = null;
    private boolean usePolyploidy = false;
    private int createdIndividualCount = 0;

    /**
     *
     * @param initialPartialOrdering
     * @param text
     * @param maxRuntime - a negative value is to run for iterations and not time
     */
    public MinimizerEA(Ordering initialPartialOrdering, Bytes text, long maxRuntime, boolean usePolyploidy) {
        this.text = text;
        this.initialPartialOrdering = initialPartialOrdering;
        this.maxRuntime = maxRuntime;
        this.usePolyploidy = usePolyploidy;
    }

    public ArrayList<String> getPopulationOverTime() {
        return this.populationOverTime;
    }

    static class FullTextBWTFactorsAndFitness {
        ArrayList<Bytes> factors;
        int fitness;

        public FullTextBWTFactorsAndFitness(ArrayList<Bytes> factors, int fitness) {
            this.factors = factors;
            this.fitness = fitness;
        }
    }
    public static FullTextBWTFactorsAndFitness runFullTextBWT(ArrayList<Byte> ordering, Bytes text) {
        ArrayList<Bytes> factors = (new Duval()).factor(ordering, text);
        BWT.Result transform = BWT.transform(text, ordering);
        int fitness = Fitness.fitnessRLE(transform);

        return new FullTextBWTFactorsAndFitness(factors, fitness);
    }

    private int fitness(ArrayList<Byte> ordering) {
        int fitness = 0;
        ArrayList<Bytes> factors = (new Duval().factor(ordering, text));
        for (Bytes factor : factors) {
            fitness += Fitness.fitnessRLE(BWT.transform(factor, ordering));
        }
        return fitness;
    }

    private int fitnessFullText(ArrayList<Byte> ordering) {
        return Fitness.fitnessRLE(BWT.transform(text, ordering));
    }

    public ArrayList<String> getBestOrderOverTime() {
        return this.bestOrderOverTime;
    }

    public ArrayList<Integer> getBestFitnessOverTime() {
        return this.bestFitnessOverTime;
    }

    public ArrayList<String> getBestFitnessOverTimeCompressed() {
        ArrayList<String> output = new ArrayList<>();
        Integer prevFitness = null;
        int duplicateCount = 0;
        for (Integer fitness : this.bestFitnessOverTime) {
            if (prevFitness == null) {
                output.add(String.valueOf(fitness));
            } else {
                if (fitness.equals(prevFitness)) {
                    duplicateCount += 1;
                } else {
                    if (duplicateCount > 0) {
                        output.add(String.format("*%d", duplicateCount));
                        duplicateCount = 0;
                    }
                    int diff = fitness - prevFitness;
                    output.add(String.format("%s%d", (diff > 0? "+":""), diff));
                }
            }

            prevFitness = fitness;
        }
        if (duplicateCount > 0) {
            output.add(String.format("*%d", duplicateCount));
        }
        return output;
    }

    private class FlatteningChoiceSet {
        private HashMap<Byte, ArrayList<Byte>> adjacencyOrdering = new HashMap<>();
        private final List<Function<ArrayList<Byte>, Void>> mutationFunctionsAdjacency = List.of(
                this::swapMutate,
                this::insertMutate
                //this::scrambleMutate
                //this::insertBlockMutate
        );

        public FlatteningChoiceSet(Ordering ordering) {
            DirectedMutableGraph<Byte, Integer> graph = ordering.getGraphRepresentation();
            Deque<Byte> visited = new LinkedList<>();
            ArrayList<Byte> nodes = new ArrayList<>((Collection<? extends Byte>) graph.getVertices());

            for(Byte c : nodes) {
                if (!visited.contains(c)) {
                    dfsCollectingChoices(c, visited, graph);
                }
            }
        }

        private void dfsCollectingChoices(Byte node, Deque<Byte> visited, DirectedGraph<Byte, Integer> graph) {
            ArrayList<Byte> outgoing = new ArrayList<>((Collection<? extends Byte>)
                    graph.getOutbound(node));
            if (!outgoing.isEmpty()) {
                adjacencyOrdering.put(node, outgoing);
                for(Byte c : outgoing) {
                    if (!visited.contains(c)) {
                        dfsCollectingChoices(c, visited, graph);
                    }
                }
            }
            visited.addFirst(node);
        }

        public FlatteningChoiceSet(FlatteningChoiceSet other) {
            this.adjacencyOrdering = new HashMap<>();
            for (Byte k : other.adjacencyOrdering.keySet()) {
                ArrayList<Byte> v = new ArrayList<>(other.adjacencyOrdering.get(k));
                this.adjacencyOrdering.put(k, v);
            }
        }

        /**
         * Return the flattened ordering as a total ordering array
         * @return The flattened ordering
         */
        public ArrayList<Byte> getAsTotalOrdering() {
            Deque<Byte> visited = new LinkedList<>();
            Set<Byte> nodes = adjacencyOrdering.keySet();

            for(Byte c : nodes) {
                if (!visited.contains(c)) {
                    _dfs(c, visited);
                }
            }

            return new ArrayList<>(visited);
        }

        private void _dfs(Byte node, Deque<Byte> visited) {
            ArrayList<Byte> outgoing = adjacencyOrdering.get(node);
            if (outgoing != null && !outgoing.isEmpty()) {
                adjacencyOrdering.put(node, outgoing);
                for(Byte c : outgoing) {
                    if (!visited.contains(c)) {
                        _dfs(c, visited);
                    }
                }
            }
            visited.addFirst(node);
        }

        private Void swapMutate(ArrayList<Byte> section) {
            int a = random.nextInt(section.size());
            int b = a;
            while (b == a) {
                b = random.nextInt(section.size());
            }

            Byte temp = section.get(a);
            section.set(a, section.get(b));
            section.set(b, temp);

            return null;
        }

        private Void insertMutate(ArrayList<Byte> section) {
            int a = random.nextInt(section.size());
            int b = a;
            while (b == a) {
                b = random.nextInt(section.size());
            }

            Byte temp = section.remove(a);
            section.add(b - (a < b? 1 : 0), temp);

            return null;
        }

        @SuppressWarnings("unused")
        private Void scrambleMutate(ArrayList<Byte> section) {
            int a = random.nextInt(section.size());
            int b = a;
            while (b == a) {
                b = random.nextInt(section.size());
            }

            int min = Math.min(a, b);
            int max = Math.max(a, b);

            ArrayList<Byte> temp = new ArrayList<>();
            for (int i = min; i < max; i++) {
                temp.add(section.get(i));
            }
            Collections.shuffle(temp, RandomHelper.get());

            for (int i = min; i < max; i++) {
                section.set(i, temp.get(i - min));
            }

            return null;
        }

        public void mutateAdjacency() {
            ArrayList<Byte> nodes = new ArrayList<>(adjacencyOrdering.keySet());

            int nodeId;
            ArrayList<Byte> section = null;
            while(section == null) {
                nodeId = random.nextInt(nodes.size());
                section = adjacencyOrdering.get(nodes.get(nodeId));
            }

            if (section.size() < 2) {
                return;
            }

            //swapMutate(section);
            int mut = random.nextInt(mutationFunctionsAdjacency.size());
            mutationFunctionsAdjacency.get(mut).apply(section);
        }
    }

    public ArrayList<Byte> runAdjacency(int numberOfRuns, boolean writeEaOverTimeData) {
        return this.runAdjacency(numberOfRuns, writeEaOverTimeData, true);
    }

    public ArrayList<Byte> runAdjacency(int numberOfRuns, boolean writeEAOverTimeData, boolean factoredFitness) {
        ArrayList<Byte> initialFlattening = initialPartialOrdering.flatten();
        int initialFitness = -1;
        if (factoredFitness) {
            initialFitness = fitness(initialFlattening);
        } else {
            initialFitness = fitnessFullText(initialFlattening);
        }

        FlatteningChoiceSet currentIndividual = new FlatteningChoiceSet(initialPartialOrdering);
        FlatteningChoiceSet initialOrdering = currentIndividual;
        //System.err.println(currentFitness);
        int currentFitness = initialFitness;
        FlatteningChoiceSet bestIndividual = currentIndividual;
        int bestFitness = currentFitness;
        if (writeEAOverTimeData) {
            bestOrderOverTime = new ArrayList<>();
            bestFitnessOverTime = new ArrayList<>();
            this.bestOrderOverTime.add(Bytes.byteToRepresentableHex(bestIndividual.getAsTotalOrdering()));
            this.bestFitnessOverTime.add(bestFitness);
        }

        class HistoricalIndividual {
            final FlatteningChoiceSet individual;
            final int fitness;

            public HistoricalIndividual(FlatteningChoiceSet currentIndividual, int currentFitness) {
                individual = currentIndividual;
                fitness = currentFitness;
            }
        }

        long timerStart = System.nanoTime();
        Stack<HistoricalIndividual> individualHistory = new Stack<>();
        for (int i = 0; i < numberOfRuns || this.maxRuntime > 0; i++) {
            FlatteningChoiceSet newIndividual = new FlatteningChoiceSet(currentIndividual);
            int j = 0;
            do {
                if (j == 25) {
                    if (individualHistory.size() >= 2) {
                        // we might get stuck without being able to mutate and keep the ordering valid
                        individualHistory.pop();
                        HistoricalIndividual prev = individualHistory.peek();
                        currentIndividual = prev.individual;
                        currentFitness = prev.fitness;
                    } else if (!individualHistory.isEmpty()) {
                        individualHistory.pop();
                        currentIndividual = initialOrdering;
                        currentFitness = initialFitness;
                    } else {
                        break;
                    }
                }
                newIndividual.mutateAdjacency();
                j += 1;
            } while (!initialPartialOrdering.totalOrderIsValid(newIndividual.getAsTotalOrdering()));

            int newFitness;
            if (factoredFitness) {
                newFitness = fitness(newIndividual.getAsTotalOrdering());
            } else {
                newFitness = fitnessFullText(newIndividual.getAsTotalOrdering());
            }
            if (newFitness <= currentFitness) {
                currentIndividual = newIndividual;
                currentFitness = newFitness;
                individualHistory.add(new HistoricalIndividual(currentIndividual, currentFitness));
                if (currentFitness <= bestFitness) {
                    bestFitness = currentFitness;
                    bestIndividual = currentIndividual;
                }
            }

            if (writeEAOverTimeData) {
                this.bestOrderOverTime.add(Bytes.byteToRepresentableHex(bestIndividual.getAsTotalOrdering()));
                this.bestFitnessOverTime.add(bestFitness);
            }

            if (this.maxRuntime > 0) {
                long timerNow = System.nanoTime();
                if (timerNow - timerStart > this.maxRuntime) {
                    break;
                }
            }

            System.gc();
        }

        System.gc();
        if (writeEAOverTimeData) {
            this.bestOrderOverTime.add(Bytes.byteToRepresentableHex(bestIndividual.getAsTotalOrdering()));
            this.bestFitnessOverTime.add(bestFitness);
        }
        return bestIndividual.getAsTotalOrdering();
    }

    public ArrayList<Byte> runTotalOrdering(int numberOfRuns) {
        return runTotalOrdering(numberOfRuns, false, false);
    }

    public ArrayList<Byte> runTotalOrdering(int numberOfRuns, boolean includeInvalid, boolean writeEAOverTimeData) {
        ArrayList<Byte> initialOrdering = initialPartialOrdering.flatten();
        int initialFitness = fitness(initialOrdering);
        ArrayList<Byte> currentIndividual = initialOrdering;
        int currentFitness = initialFitness;
        ArrayList<Byte> bestIndividual = currentIndividual;
        int bestFitness = currentFitness;
        bestOrderOverTime = null;
        bestFitnessOverTime = null;
        if (writeEAOverTimeData) {
            bestOrderOverTime = new ArrayList<>();
            bestFitnessOverTime = new ArrayList<>();
            this.bestOrderOverTime.add(Bytes.byteToRepresentableHex(bestIndividual));
            this.bestFitnessOverTime.add(bestFitness);
        }

        class HistoricalIndividual {
            final ArrayList<Byte> individual;
            final int fitness;

            public HistoricalIndividual(ArrayList<Byte> currentIndividual, int currentFitness) {
                individual = currentIndividual;
                fitness = currentFitness;
            }
        }

        long timerStart = System.nanoTime();
        Stack<HistoricalIndividual> individualHistory = new Stack<>();
        for (int i = 0; i < numberOfRuns || this.maxRuntime > 0; i++) {
            ArrayList<Byte> newIndividual = new ArrayList<>(currentIndividual);
            int j = 0;
            do {
                if (j == 25) {
                    if (individualHistory.size() >= 2) {
                        // we might get stuck without being able to mutate and keep the ordering valid
                        individualHistory.pop();
                        HistoricalIndividual prev = individualHistory.peek();
                        currentIndividual = prev.individual;
                        currentFitness = prev.fitness;
                    } else if (!individualHistory.isEmpty()) {
                        individualHistory.pop();
                        currentIndividual = initialOrdering;
                        currentFitness = initialFitness;
                    } else {
                        break;
                    }
                }
                newIndividual = mutateTotalOrdering(newIndividual);
                j += 1;
            } while (!includeInvalid && !initialPartialOrdering.totalOrderIsValid(newIndividual));
            int newFitness = fitness(newIndividual);
            if (newFitness <= currentFitness) {
                //System.err.println(newFitness);
                currentIndividual = newIndividual;
                currentFitness = newFitness;
                if (!includeInvalid) {
                    individualHistory.add(new HistoricalIndividual(currentIndividual, currentFitness));
                }
                if (currentFitness <= bestFitness) {
                    bestFitness = currentFitness;
                    bestIndividual = currentIndividual;
                }
            }

            if (writeEAOverTimeData) {
                this.bestOrderOverTime.add(Bytes.byteToRepresentableHex(bestIndividual));
                this.bestFitnessOverTime.add(bestFitness);
            }

            if (this.maxRuntime > 0) {
                long timerNow = System.nanoTime();
                if (timerNow - timerStart > this.maxRuntime) {
                    break;
                }
            }

            System.gc();
        }

        System.gc();
        if (writeEAOverTimeData) {
            this.bestOrderOverTime.add(Bytes.byteToRepresentableHex(bestIndividual));
            this.bestFitnessOverTime.add(bestFitness);
        }
        return bestIndividual;
    }

    @FunctionalInterface
    interface MutationFunctionInterface<A, B, C> {
        A apply(B value, C log);
    }
    private final List<MutationFunctionInterface<ArrayList<Byte>, ArrayList<Byte>, StringBuilder>> mutationFunctionsTotalOrdering = List.of(
        this::insertBlockMutate,
        this::swapBlockMutate
    );

    private ArrayList<Byte> insertBlockMutate(ArrayList<Byte> section, StringBuilder log) {
        int sectionSize = section.size();
        Integer blockSize = null;
        int a = 0, b = 0;
        if (log != null) {
            log.append("insert block, ");
        }

        while (blockSize == null || blockSize == 0) {
            // move a section beginning at a + a block size to after the position at b
            a = random.nextInt(section.size());
            b = a;
            while (b == a) {
                b = random.nextInt(section.size());
            }
            blockSize = null;
            while (blockSize == null || !(a + blockSize < sectionSize)) {
                int bound = Math.abs(a - b) - 1;
                if (bound == 0) {
                    blockSize = null;
                    break;
                }
                blockSize = random.nextInt(bound);
            }
        }

        List<Byte> temp = section.subList(a, a + blockSize);
        List<Byte> sectionBefore = section.subList(0, a);
        List<Byte> sectionAfter = section.subList(a + blockSize, sectionSize);
        section = new ArrayList<>(sectionBefore);
        section.addAll(sectionAfter);

        boolean movingBelow = a > b;
        sectionBefore = section.subList(0, b - (movingBelow? 0 : blockSize) + 1);
        sectionAfter = section.subList(b - (movingBelow? 0 : blockSize) + 1, section.size());
        section = new ArrayList<>(sectionBefore);
        section.addAll(temp);
        section.addAll(sectionAfter);

        if (log != null) {
            log.append(a);
            log.append("+");
            log.append(blockSize);
            log.append("->");
            log.append(b);
        }

        return section;
    }

    private ArrayList<Byte> swapBlockMutate(ArrayList<Byte> section, StringBuilder log) {
        int sectionSize = section.size();
        Integer blockSize = null;
        int a = 0, b = 0;
        if (log != null) {
            log.append("swap, ");
        }

        while (blockSize == null || blockSize == 0) {
            // move a section beginning at a + a block size to after the position at b
            a = random.nextInt(section.size());
            b = a;
            blockSize = null;
            while (blockSize == null || !(a + blockSize < sectionSize) || !(b + blockSize < sectionSize)) {
                b = random.nextInt(section.size());
                if (a == b) {
                    continue;
                }
                int bound = Math.abs(a - b) - 1;
                if (bound == 0) {
                    blockSize = null;
                    break;
                }
                blockSize = random.nextInt(bound);
            }
        }

        for (int i = 0; i < blockSize; i++) {
            Byte temp = section.get(a + i);
            section.set(a + i, section.get(b + i));
            section.set(b + i, temp);
        }
        if (log != null) {
            log.append(a);
            log.append("->");
            log.append(b);
        }

        return section;
    }

    private ArrayList<Byte> mutateTotalOrdering(ArrayList<Byte> newIndividual) {
        return mutateTotalOrdering(newIndividual, null);
    }

    private ArrayList<Byte> mutateTotalOrdering(ArrayList<Byte> newIndividual, StringBuilder log) {
        int mut = random.nextInt(mutationFunctionsTotalOrdering.size());
        if (log != null) {
            log.append("Mutated with ");
        }
        return mutationFunctionsTotalOrdering.get(mut).apply(newIndividual, log);
    }

    private class Individual implements Comparable<Individual> {
        private final int N = 2;
        private Integer fitness;
        private ArrayList<ArrayList<Byte>> value = new ArrayList<>();
        private int bestIndex;
        boolean polyploidy;
        Function<ArrayList<Byte>, Integer> fitnessFunction;
        private ArrayList<Individual> parents = null;
        private int createdIteration;
        private String createdValueFrom = "";
        private final int id;

        public Individual(ArrayList<Byte> value, Function<ArrayList<Byte>, Integer> fitnessFunction,
                          boolean polyploidy, int iteration) {
            this.value.add(value);
            this.fitness = fitnessFunction.apply(value);
            this.bestIndex = 0;
            this.polyploidy = polyploidy;
            this.fitnessFunction = fitnessFunction;
            this.createdIteration = iteration;
            this.id = createdIndividualCount++;
        }

        public Individual(Individual other) {
            this.value = new ArrayList<>(other.value);
            this.fitness = other.fitness;
            this.bestIndex = other.bestIndex;
            this.polyploidy = other.polyploidy;
            this.fitnessFunction = other.fitnessFunction;
            this.createdIteration = other.createdIteration;
            this.createdValueFrom = "";
            this.parents = null;
            this.id = createdIndividualCount++;
        }

        @Override
        public int compareTo(Individual individual) {
            if (this.parents != null) {
                // we should prefer offspring to parents in the case of equal fitness
                if (this.parents.contains(individual) && this.fitness.compareTo(individual.fitness) == 0) {
                    return -1;
                }
            }
            return this.fitness.compareTo(individual.fitness);
        }

        public ArrayList<Byte> getValue() {
            return this.value.get(this.bestIndex);
        }

        public void mutate() {
            if (this.polyploidy) {
                Random random = RandomHelper.get();
                int index = random.nextInt(N);
                StringBuilder sb = new StringBuilder();
                this.value.set(index, mutateTotalOrdering(this.value.get(index), sb));
                this.createdValueFrom += sb.toString();
            } else {
                StringBuilder sb = new StringBuilder();
                this.value.set(0, mutateTotalOrdering(this.value.get(0), sb));
                this.createdValueFrom += sb.toString();
            }
            checkForBestFitness();
        }

        private void addParent(Individual other) {
            if (this.parents == null) {
                this.parents = new ArrayList<>();
            }
            this.parents.add(other);
        }

        public ArrayList<Individual> crossover(Individual other, Crossover<Byte> crossover, int iteration) {
            StringBuilder sb = new StringBuilder();
            ArrayList<ArrayList<Byte>> crossoverResult = crossover.crossover(this.getValue(), other.getValue(), sb);
            ArrayList<Individual> returning = new ArrayList<>();
            for (ArrayList<Byte> bytes : crossoverResult) {
                Individual offspring = new Individual(bytes, this.fitnessFunction, this.polyploidy, iteration);
                offspring.addParent(this);
                offspring.addParent(other);
                JSONObject jsonObject = new JSONObject();
                jsonObject.put("p1", Bytes.byteToRepresentableHex(this.getValue()));
                jsonObject.put("p2", Bytes.byteToRepresentableHex(other.getValue()));
                jsonObject.put("p1i", this.getId());
                jsonObject.put("p2i", other.getId());
                sb.append(": ");
                sb.append(jsonObject);
                offspring.createdValueFrom = sb.toString();
                returning.add(offspring);
            }

            return returning;
        }

        public void become(ArrayList<Byte> improvement) {
            this.value.set(0, improvement);
            this.checkForBestFitness();
            createdValueFrom += "improved using local search ";
        }

        public Individual mutateCopy(int iteration) {
            Individual other = new Individual(this);
            other.mutate();
            other.createdIteration = iteration;
            return other;
        }

        private void checkForBestFitness() {
            int bestIndex = -1;
            Integer bestFitness = null;
            for (int i = 0; i < (this.polyploidy? N : 1); i++) {
                int fitness = fitnessFunction.apply(this.value.get(i));
                if (bestFitness == null || fitness < bestFitness) {
                    bestFitness = fitness;
                    bestIndex = i;
                }
            }
            this.fitness = bestFitness;
            this.bestIndex = bestIndex;
        }

        public Integer getFitness() {
            return this.fitness;
        }

        public int getCreatedIteration() {
            return this.createdIteration;
        }

        public String getLog() {
            return this.createdValueFrom;
        }

        public int getId() {
            return this.id;
        }
    }

    public ArrayList<Byte> runPopulationCrossover(int numberOfRuns, boolean biasedStart, boolean writeEAOverTimeData) {
        Crossover<Byte> crossover = null; //= new CrossoverOrder<>();
        ArrayList<Individual> population = new ArrayList<>();
        bestOrderOverTime = null;
        bestFitnessOverTime = null;
        if (writeEAOverTimeData) {
            bestOrderOverTime = new ArrayList<>();
            bestFitnessOverTime = new ArrayList<>();
        }

        HashSet<Byte> alphabetSet = new HashSet<>();
        for (Byte b : this.text) {
            alphabetSet.add(b);
        }
        ArrayList<Byte> alphabet = new ArrayList<>(alphabetSet);

        for (int i = 0; i < (biasedStart? 9:10); i++) {
            Collections.shuffle(alphabet, RandomHelper.get());
            population.add(new Individual(new ArrayList<>(alphabet), this::fitness, this.usePolyploidy, -1));
        }
        if (biasedStart) {
            population.add(new Individual(this.initialPartialOrdering.flatten(), this::fitness, this.usePolyploidy, -1));
        }
        System.gc();

        long timerStart = System.nanoTime();
        for (int i = 0; i < numberOfRuns || this.maxRuntime > 0; i++) {
            int posA, posB;
            posA = posB = random.nextInt(population.size());
            while(posB == posA) {
                posB = random.nextInt(population.size());
            }

            if (random.nextInt(100) < 80) {
                ArrayList<Individual> newIndividuals = population.get(posA).crossover(population.get(posB), crossover, i);
                boolean mutate = (random.nextInt(100) < 10);
                for (Individual individual : newIndividuals) {
                    if (mutate) {
                        individual.mutate();
                    }
                    population.add(individual);
                }
            } else {
                for (int pos : new int[]{posA, posB}) {
                    population.add(population.get(pos).mutateCopy(i));
                }
            }

            Collections.sort(population);
            population = new ArrayList<>(population.subList(0, 10));
            
            if (writeEAOverTimeData) {
                this.bestOrderOverTime.add(Bytes.byteToRepresentableHex(population.get(0).getValue()));
                this.bestFitnessOverTime.add(population.get(0).fitness);
            }

            if (this.maxRuntime > 0) {
                long timerNow = System.nanoTime();
                if (timerNow - timerStart > this.maxRuntime) {
                    break;
                }
            }
            System.gc();
        }

        Collections.sort(population);
        if (writeEAOverTimeData) {
            this.bestOrderOverTime.add(Bytes.byteArrayToRepresentableHex(population.get(0).getValue()));
            this.bestFitnessOverTime.add(population.get(0).fitness);
        }
        return population.get(0).getValue();
    }

    static class DiversityMeasure {
        float phenotype;
        float genotype;
        public DiversityMeasure(float p, float g) {
            this.phenotype = p;
            this.genotype = g;
        }

        @Override
        public String toString() {
            return "DiversityMeasure{" +
                    "phenotype=" + phenotype +
                    ", genotype=" + genotype +
                    '}';
        }
    }
    private DiversityMeasure calculatePopulationDiversity(ArrayList<Individual> population) {
        HashSet<Integer> uniqueFitness = new HashSet<>();
        for (Individual i : population) {
            uniqueFitness.add(i.getFitness());
        }

        float p = ((float)uniqueFitness.size() - 1) / (population.size() - 1);
        float g = 0;
        return new DiversityMeasure(p, g);
    }

    public ArrayList<Byte> runPopulationCrossoverWithWholeTextBWT(int numberOfRuns, boolean biasedStart, boolean writeEAOverTimeData) {
        Crossover<Byte> crossover = null;// = new CrossoverOrder<>();
        ArrayList<Individual> population = new ArrayList<>();
        bestOrderOverTime = null;
        bestFitnessOverTime = null;
        if (writeEAOverTimeData) {
            bestOrderOverTime = new ArrayList<>();
            bestFitnessOverTime = new ArrayList<>();
            populationOverTime = new ArrayList<>();
        }

        HashSet<Byte> alphabetSet = new HashSet<>();
        for (Byte b : this.text) {
            alphabetSet.add(b);
        }
        ArrayList<Byte> alphabet = new ArrayList<>(alphabetSet);

        for (int i = 0; i < (biasedStart? 9:10); i++) {
            Collections.shuffle(alphabet, RandomHelper.get());
            population.add(new Individual(new ArrayList<>(alphabet), this::fitnessFullText, this.usePolyploidy, -1));
        }
        if (biasedStart) {
            population.add(new Individual(this.initialPartialOrdering.flatten(), this::fitnessFullText, this.usePolyploidy, -1));
        }
        System.gc();
        Collections.sort(population);
        // we want to log the entire initial population
        logOverTimeData(writeEAOverTimeData, population, true, -1, true, null);

        long timerStart = System.nanoTime();
        int i;
        for (i = 0; i < numberOfRuns || this.maxRuntime > 0; i++) {
            int posA, posB;
            posA = posB = random.nextInt(population.size());
            while(posB == posA) {
                posB = random.nextInt(population.size());
            }

            ArrayList<Individual> tempPopulation = new ArrayList<>();
            if (random.nextInt(100) < 80) {
                ArrayList<Individual> newIndividuals = population.get(posA).crossover(population.get(posB), crossover, i);
                tempPopulation.add(population.remove(posA));
                if (posA < posB) {
                    posB--;
                }
                tempPopulation.add(population.remove(posB));
                boolean mutate = (random.nextInt(100) < 10);
                for (Individual individual : newIndividuals) {
                    if (mutate) {
                        individual.mutate();
                    }
                    tempPopulation.add(individual);
                }
            } else {
                for (int pos : new int[]{posA, posB}) {
                    tempPopulation.add(population.get(pos).mutateCopy(i));
                }
                tempPopulation.add(population.remove(posA));
                if (posA < posB) {
                    posB--;
                }
                tempPopulation.add(population.remove(posB));
            }

            Collections.sort(tempPopulation);
            ArrayList<Individual> tempPopulationKeep = new ArrayList<>(tempPopulation.subList(0, 2));
            population.addAll(tempPopulationKeep);
            boolean populationImproved = false;
            for (Individual individual : tempPopulationKeep) {
                if (individual.getCreatedIteration() == i) {
                    populationImproved = true;
                    break;
                }
            }
            //System.err.println(calculatePopulationDiversity(population));
            Collections.sort(population);

            logOverTimeData(writeEAOverTimeData, population, populationImproved, i, false, tempPopulation.subList(2,4));

            if (this.maxRuntime > 0) {
                long timerNow = System.nanoTime();
                //System.err.printf("%d %d%n", timerNow - timerStart, this.maxRuntime);
                if (timerNow - timerStart > this.maxRuntime) {
                    break;
                }
            }
            System.gc();
        }

        Collections.sort(population);
        // we want to log the entire population in the final entry
        logOverTimeData(writeEAOverTimeData, population, true, i, true, null);
        System.err.println("Ending ea runs");
        return population.get(0).getValue();
    }

    private void logOverTimeData(boolean writeEAOverTimeData, ArrayList<Individual> population,
                                 boolean populationImproved, int iteration, boolean logAllIndividuals,
                                 List<Individual> removedIndividuals) {
        if (writeEAOverTimeData) {
            this.bestOrderOverTime.add(Bytes.byteToRepresentableHex(population.get(0).getValue()));
            this.bestFitnessOverTime.add(population.get(0).fitness);

            if (populationImproved) {
                ArrayList<JSONObject> individuals = new ArrayList<>();
                for (Individual individual : population) {
                    if (individual.getCreatedIteration() == iteration || logAllIndividuals) {
                        JSONObject jsonObject = new JSONObject();
                        jsonObject.put("o", Bytes.byteToRepresentableHex(individual.getValue()));
                        jsonObject.put("v", individual.getFitness());
                        jsonObject.put("l", individual.getLog());
                        jsonObject.put("i", individual.getId());
                        individuals.add(jsonObject);
                    }
                }
                ArrayList<JSONObject> removedIndividualsJSON = new ArrayList<>();
                if (removedIndividuals != null) {
                    for (Individual individual : removedIndividuals) {
                        JSONObject jsonObject = new JSONObject();
                        jsonObject.put("o", Bytes.byteToRepresentableHex(individual.getValue()));
                        jsonObject.put("v", individual.getFitness());
                        jsonObject.put("l", individual.getLog());
                        jsonObject.put("i", individual.getId());
                        removedIndividualsJSON.add(jsonObject);
                    }
                }
                if (!individuals.isEmpty()) {
                    JSONObject jsonObject = new JSONObject();
                    jsonObject.put("i", iteration);
                    for (JSONObject individual : individuals) {
                        jsonObject.accumulate("p", individual);
                    }
                    if (!removedIndividualsJSON.isEmpty()) {
                        for (JSONObject individual : removedIndividualsJSON) {
                            jsonObject.accumulate("r", individual);
                        }
                    }
                    this.populationOverTime.add(jsonObject.toString());
                }
            }
        }
    }

    private void logOverTimeDataLocalSearch(boolean writeEAOverTimeData, ArrayList<LocalSearch.Result> improvements,
                                            int iteration, LocalSearch.RunResult result, int threads) {
        if (writeEAOverTimeData) {
            ArrayList<JSONObject> individuals = new ArrayList<>();
            for (Iterator<LocalSearch.Result> iterator = improvements.iterator(); iterator.hasNext(); ) {
                LocalSearch.Result improvement = iterator.next();
                JSONObject jsonObject = new JSONObject();
                StringBuilder sb = new StringBuilder();
                if (improvement.nonImprovements > 0) {
                    sb.append("* ").append(improvement.nonImprovements).append("\n");
                }
                sb.append(Bytes.byteArrayToRepresentableHex(improvement.ordering)).append(": ").append(improvement.fitness);
                if (!iterator.hasNext() && result.nonImprovements > 0) {
                    sb.append("* ").append(result.nonImprovements).append("\n");
                }
                jsonObject.put("d", sb.toString());
                individuals.add(jsonObject);
            }
            if (!individuals.isEmpty()) {
                JSONObject jsonObject = new JSONObject();
                jsonObject.put("s", result.totalSteps);
                jsonObject.put("ns", result.timerEnd - result.timerStart);
                jsonObject.put("t", threads);
                jsonObject.put("it", iteration);
                for (JSONObject individual : individuals) {
                    jsonObject.accumulate("i", individual);
                }
                this.populationOverTime.add(jsonObject.toString());
            }
        }
    }

    public ArrayList<Byte> runPopulationCrossoverWithWholeTextBWTAndLocalSearchBursts(
            int numberOfRuns, boolean biasedStart, boolean writeEAOverTimeData, int threadCount) {
        System.err.println("popCrossoverWholeTextLocalSearchBurst");
        Crossover<Byte> crossover = null; // = new CrossoverOrder<>();
        ArrayList<Individual> population = new ArrayList<>();
        bestOrderOverTime = null;
        bestFitnessOverTime = null;
        if (writeEAOverTimeData) {
            bestOrderOverTime = new ArrayList<>();
            bestFitnessOverTime = new ArrayList<>();
            populationOverTime = new ArrayList<>();
        }

        HashSet<Byte> alphabetSet = new HashSet<>();
        for (Byte b : this.text) {
            alphabetSet.add(b);
        }
        ArrayList<Byte> alphabet = new ArrayList<>(alphabetSet);

        for (int i = 0; i < (biasedStart? 9:10); i++) {
            Collections.shuffle(alphabet, RandomHelper.get());
            population.add(new Individual(new ArrayList<>(alphabet), this::fitnessFullText, this.usePolyploidy, -1));
        }
        if (biasedStart) {
            population.add(new Individual(this.initialPartialOrdering.flatten(), this::fitnessFullText, this.usePolyploidy, -1));
        }
        System.gc();
        Collections.sort(population);
        // we want to log the entire initial population
        logOverTimeData(writeEAOverTimeData, population, true, -1, true, null);

        long timerStart = System.nanoTime();
        int i;
        boolean exitOuterLoop = false;
        for (i = 0; i < numberOfRuns || this.maxRuntime > 0; i++) {
            if (exitOuterLoop) {
                break;
            }
            for (int j = 0; j < 500; j++) {
                int posA, posB;
                posA = posB = random.nextInt(population.size());
                while (posB == posA) {
                    posB = random.nextInt(population.size());
                }

                ArrayList<Individual> tempPopulation = new ArrayList<>();
                if (random.nextInt(100) < 80) {
                    ArrayList<Individual> newIndividuals = population.get(posA).crossover(population.get(posB), crossover, i);
                    tempPopulation.add(population.remove(posA));
                    if (posA < posB) {
                        posB--;
                    }
                    tempPopulation.add(population.remove(posB));
                    boolean mutate = (random.nextInt(100) < 10);
                    for (Individual individual : newIndividuals) {
                        if (mutate) {
                            individual.mutate();
                        }
                        tempPopulation.add(individual);
                    }
                } else {
                    for (int pos : new int[]{posA, posB}) {
                        tempPopulation.add(population.get(pos).mutateCopy(i));
                    }
                    tempPopulation.add(population.remove(posA));
                    if (posA < posB) {
                        posB--;
                    }
                    tempPopulation.add(population.remove(posB));
                }

                Collections.sort(tempPopulation);
                ArrayList<Individual> tempPopulationKeep = new ArrayList<>(tempPopulation.subList(0, 2));
                population.addAll(tempPopulationKeep);
                boolean populationImproved = false;
                for (Individual individual : tempPopulationKeep) {
                    if (individual.getCreatedIteration() == i) {
                        populationImproved = true;
                        break;
                    }
                }
                //System.err.println(calculatePopulationDiversity(population));
                Collections.sort(population);

                logOverTimeData(writeEAOverTimeData, population, populationImproved, i, false, tempPopulation.subList(2, 4));

                if (this.maxRuntime > 0) {
                    long timerNow = System.nanoTime();
                    if (timerNow - timerStart > this.maxRuntime) {
                        exitOuterLoop = true;
                        break;
                    }
                }
                System.gc();
            }

            for (Individual individual : population) {
                LocalSearch localSearch = new LocalSearch(individual.getValue());
                localSearch.noOutput();
                localSearch.timeLimit(timerStart, (this.maxRuntime < 0) ? (10 * 1000 * 1_000_000.0) : this.maxRuntime);
                localSearch.limitSearchSteps(25_000);
                LocalSearch.RunResult results = localSearch.run(text, false, threadCount);
                ArrayList<LocalSearch.Result> improvements = results.getImprovements();
                individual.become(improvements.get(improvements.size() - 1).ordering);
                logOverTimeDataLocalSearch(writeEAOverTimeData, improvements, i, results, threadCount);

                if (this.maxRuntime > 0) {
                    long timerNow = System.nanoTime();
                    if (timerNow - timerStart > this.maxRuntime) {
                        exitOuterLoop = true;
                        break;
                    }
                }
            }
        }

        Collections.sort(population);
        // we want to log the entire population in the final entry
        logOverTimeData(writeEAOverTimeData, population, true, i, true, null);
        return population.get(0).getValue();
    }
}
