import org.apache.commons.compress.compressors.deflate.DeflateCompressorOutputStream;
import java.io.*;
import java.nio.charset.Charset;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.concurrent.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.zip.GZIPInputStream;
import java.util.zip.GZIPOutputStream;

public class ApplicationMinimizationFDA {
    private long timerStart;
    private boolean runEAForLongFixedTime = false;
    private boolean runEACrossoverForLongFixedTime = false;
    private boolean runEACrossoverBiasedStart = false;
    private boolean writeEAOverTimeData = false;
    private boolean runFullTextOnly = false;
    private long eaFixedTimeNs = 13L * 60 * 60 * 1000 * 1_000_000; // 13 hrs 46800000000000
    private boolean changedTimeLimit = false;
    private boolean usePolyploidalEAIndividuals = false;
    private boolean runLocalSearch = false;
    private boolean restrictSwapToBeginningOfOrdering = false;
    private boolean threadLocalSearch = false;
    private int threadLocalSearchCount = 12;
    private ArrayList<Byte> passedOrdering;
    private boolean runFullTextWithLocalSearch = false;
    private boolean localSearchIncludeInsertion = false;
    private int maxLocalSearchInsertionMovement = 1;
    private boolean randomiseNeighbourOrderInLocalSearch = false;
    private boolean reverseNeighbourOrderInLocalSearch = false;
    private boolean localSearchRetainUnsuccessfulOrderings = false;
    private boolean localSearchTakeFirstReturnedValue = false;
    private int localSearchIterationCount = 10;
    private boolean localSearchExcludeExtras = false;
    private boolean outputBzipOnly = false;
    private boolean excludeSwapLocalSearch = false;
    private boolean runLocalSearchCrossover = false;
    private boolean usingOrderableSections = false;
    private boolean includebwtstrings = false;
    private boolean runEAAdjacency = false;
    private boolean localSearchFirstAppearanceOnly = false;
    private boolean localSearchReverseSwapInsertNeighbourCheckOrder = false;
    private boolean ungzipInputData = false;
    private ArrayList<String> localSearchAllowedOrderings = null;
    private int localSearchStepLimit = -1;

    public void run(String[] args) {
        System.err.println(args[0]);

        ArrayList<String> argList = new ArrayList<String>(Arrays.asList(args));
        if (argList.contains("ungzipInputData")) {
            this.ungzipInputData = true;
        }

        Bytes text = null;
        if (args[0].endsWith(".fna.gz")) {
            HashMap<String, String> data = null;
            GZIPInputStream gzip = null;
            try {
                gzip = new GZIPInputStream(new FileInputStream(args[0]));
            } catch (IOException e) {
                e.printStackTrace();
            }
            assert gzip != null;
            BufferedReader reader = new BufferedReader(new InputStreamReader(gzip));
            data = FastaHelper.fastaToMap(reader);
            if (data.size() != 1) {
                for (Map.Entry<String, String> entry : data.entrySet()) {
                    //throw new IllegalStateException("Invalid fna, " + data.size() + " parts in " + args[0]);
                    System.out.println(">" + entry.getKey());
                    if (argList.contains("permutations")) {
                        runPermutationBWTs(new Bytes(entry.getValue().getBytes()));
                    } else {
                        runOrderingSelectionMethods(new Bytes(entry.getValue().getBytes()));
                    }
                }
                return;
            }
            text = new Bytes(data.get(data.keySet().iterator().next()).getBytes(Charset.defaultCharset()));
        } else if (args[0].endsWith(".fasta")) {
            HashMap<String, String> data = null;
            InputStream fstream = null;
            try {
                fstream = new FileInputStream(args[0]);
            } catch (IOException e) {
                e.printStackTrace();
            }
            assert fstream != null;
            BufferedReader reader = new BufferedReader(new InputStreamReader(fstream));
            data = FastaHelper.fastaToMap(reader);
            if (data.size() != 1) {
                for (Map.Entry<String, String> entry : data.entrySet()) {
                    //throw new IllegalStateException("Invalid fna, " + data.size() + " parts in " + args[0]);
                    System.out.println(">" + entry.getKey());
                    if (argList.contains("permutations")) {
                        if (argList.contains("includebwtstrings")) {
                            this.includebwtstrings = true;
                            System.err.println("include bwts");
                        }
                        runPermutationBWTs(new Bytes(entry.getValue().getBytes()));
                    } else {
                        runOrderingSelectionMethods(new Bytes(entry.getValue().getBytes()));
                    }
                }
                return;
            }
            text = new Bytes(data.get(data.keySet().iterator().next()).getBytes(Charset.defaultCharset()));
        } else {
            /*Reader reader = null;
            File file = new File(args[0]);
            try {
                reader = new InputStreamReader(
                        new BOMInputStream(new FileInputStream(file), false)
                );
            } catch (FileNotFoundException e) {
                e.printStackTrace();
            }*/
            /*StringBuilder sb = new StringBuilder();
            char[] buf = new char[255];
            int read = 0;
            while (true) {
                assert reader != null;
                try {
                    if ((read = reader.read(buf, 0, buf.length)) == -1) break;
                } catch (Exception e) {
                    e.printStackTrace();
                }
                sb.append(buf, 0, read);
            }
            text = sb.toString();
            try {
                reader.close();
            } catch (IOException e) {
                e.printStackTrace();
            }*/

            if (args[0].endsWith(".gz") && ungzipInputData) {
                GZIPInputStream gzip = null;
                try {
                    gzip = new GZIPInputStream(new FileInputStream(args[0]));
                    BufferedInputStream inputStream = new BufferedInputStream(gzip);
                    /*text = new Bytes();
                    int b;
                    while((b = inputStream.read()) != -1) {
                        text.append((byte) b);
                    }*/
                    text = new Bytes(inputStream.readAllBytes());
                } catch (IOException e) {
                    e.printStackTrace();
                }
            } else {
                try {
                    text = new Bytes(Files.readAllBytes(Path.of(args[0])));
                } catch (IOException e) {
                    e.printStackTrace();
                }
            }
        }
        assert text != null;
        System.err.println(text.length());

        /*ArrayList<Byte> o = new ArrayList<>();
        String t = "[0x0a, 0x09, 0x20, C, ), $, =, &, W, ,, ', %, +, -, \\, ., 8, 0, 1, 2, ?, 4, 5, 6, 7, I, 9, ;, z, 3, \", <, M, :, A, 0x7d, T, 0x5d, D, E, /, _, p, N, j, B, >, G, U, P, S, !, v, x, n, s, q, ^, k, J, 0x7b, w, Z, L, (, a, |, c, R, *, f, g, 0x5b, i, d, O, b, H, X, m, K, Y, Q, r, e, V, t, F, l, u, h, y, o, `, ~]";
        orderingFromStringFormat(o, t);

        //text = Fitness.RLEtext(text);
        BWT.Result tr = BWT.transform(text, o);
        o = MoveToFront.transform(tr.getTransformedText(), o);
        text = Fitness.RLEtext(text);
        com.sauljohnson.huff.HuffmanCompressor compressor = new com.sauljohnson.huff.HuffmanCompressor();
        com.sauljohnson.huff.HuffmanCompressionResult cres = compressor.compress(text.toArray());
        text = new Bytes(cres.getData());*/

        if (argList.contains("EAFixedTime")) {
            this.runEAForLongFixedTime = true;
            this.runEACrossoverForLongFixedTime = true;
        }
        if (argList.contains("EACrossoverFixedTime")) {
            this.runEACrossoverForLongFixedTime = true;
        }
        if (argList.contains("EACrossoverBiasedStart")) {
            this.runEACrossoverBiasedStart = true;
        }
        if (argList.contains("WriteEAOverTimeData")) {
            this.writeEAOverTimeData = true;
        }
        if (argList.contains("FullTextOnly")) {
            this.runFullTextOnly = true;
        }
        if (argList.contains("EAAdjacency")) {
            this.runEAAdjacency = true;
        }
        if (argList.contains("PolyEA")) {
            this.usePolyploidalEAIndividuals = true;
        }
        if (argList.contains("LocalSearch")) {
            this.runLocalSearch = true;
        }
        if (argList.contains("ThreadLocalSearch")) {
            this.threadLocalSearch = true;
            int argIndex = argList.indexOf("ThreadLocalSearch");
            if (argList.size() - 1 > argIndex && argList.get(argIndex + 1).startsWith("=")) {
                this.threadLocalSearchCount = Integer.parseInt(argList.get(argIndex + 1).substring(1));
                System.err.printf("Threads for local search %d%n", threadLocalSearchCount);
            }
        }
        if (argList.contains("EAFullTextWithLocalSearch")) {
            this.runFullTextWithLocalSearch = true;
            this.runFullTextOnly = true;
        }
        if (argList.contains("Ordering")) {
            int argIndex = argList.indexOf("Ordering");
            if (argList.size() - 1 > argIndex) {
                String orderingString = args[argIndex + 1];
                this.passedOrdering = new ArrayList<>();
                if (orderingFromStringFormat(this.passedOrdering, orderingString)) return;
                System.err.println(orderingBytesToRepresentableText(this.passedOrdering));
            } else {
                System.err.println("Missing ordering");
                return;
            }
        }
        if (argList.contains("Seed")) {
            int argIndex = argList.indexOf("Seed");
            if (argList.size() - 1 > argIndex) {
                long seed;
                seed = Long.parseLong(args[argIndex + 1]);
                RandomHelper.get().setSeed(seed);
                System.err.printf("Set random seed to %d%n", seed);
            } else {
                System.err.println("Missing seed");
                return;
            }
        }
        if (argList.contains("TimeLimit")) {
            int argIndex = argList.indexOf("TimeLimit");
            if (argList.size() - 1 > argIndex) {
                String limitString = args[argIndex + 1];
                eaFixedTimeNs = Long.parseLong(limitString) * 60 * 60 * 1000 * 1_000_000; // hrs to ns
                this.changedTimeLimit = true;
                System.err.printf("limited to %s hrs%n", limitString);
            } else {
                System.err.println("Missing time limit (hours)");
                return;
            }
        }
        if (argList.contains("LocalSearchIterations")) {
            int argIndex = argList.indexOf("LocalSearchIterations");
            if (argList.size() - 1 > argIndex) {
                String limitString = args[argIndex + 1];
                localSearchIterationCount = Integer.parseInt(args[argIndex + 1]);
                System.err.printf("Set number of local search iterations to %s%n", limitString);
            } else {
                System.err.println("Missing number of iterations");
                return;
            }
        }
        if (argList.contains("LocalSearchInsertionMovementMax")) {
            int argIndex = argList.indexOf("LocalSearchInsertionMovementMax");
            if (argList.size() - 1 > argIndex) {
                String limitString = args[argIndex + 1];
                maxLocalSearchInsertionMovement = Integer.parseInt(args[argIndex + 1]);
                System.err.printf("Set max length of local search insertion movement to %s%n", limitString);
            } else {
                System.err.println("Missing max insertion size");
                return;
            }
        }
        if (argList.contains("LocalSearchRandomizeNeighbourOrder")) {
            this.randomiseNeighbourOrderInLocalSearch = true;
        }
        if (argList.contains("LocalSearchReverseNeighbourOrder")) {
            this.reverseNeighbourOrderInLocalSearch = true;
        }
        if (argList.contains("LocalSearchRetainUnsuccessfulOrderings")) {
            this.localSearchRetainUnsuccessfulOrderings = true;
        }
        if (argList.contains("LocalSearchIncludeInsertion")) {
            this.localSearchIncludeInsertion = true;
        }
        if (argList.contains("LocalSearchExcludeSwap")) {
            this.excludeSwapLocalSearch = true;
        }
        if (argList.contains("LocalSearchCrossover")) {
            this.runLocalSearchCrossover = true;
        }
        if (argList.contains("LocalSearchFirstAppearanceOnly")) {
            this.localSearchFirstAppearanceOnly = true;
        }
        if (argList.contains("LocalSearchReverseSwapInsertNeighbourCheckOrder")) {
            this.localSearchReverseSwapInsertNeighbourCheckOrder = true;
        }
        int argIndex;
        if ((argIndex = argList.indexOf("outputBWT")) != -1) {
            if (args.length < argIndex + 2) {
                System.err.println("Required format: outputBWT [ordering] [output file]");
                return;
            }
            System.err.println("Writing BWT output");
            ArrayList<Byte> ordering = new ArrayList<>();
            String orderingString = args[argIndex + 1];
            if (orderingFromStringFormat(ordering, orderingString)) return;
            System.err.println(orderingBytesToRepresentableText(ordering));

            //ArrayList<Bytes> factors = new Duval()).factor(ordering, text);
            try {
                FileWriter writer = new FileWriter(args[argIndex + 2]);
                //for (Bytes factor : factors) {
                BWT.Result result = BWT.transform(text, ordering);
                BWT.PartialSuffixArray sa = result.suffixArray();
                System.err.println("SA size is " + sa.size());
                for (int i = 0; i < sa.size(); i++) {
                    WrappedString wrapped = new WrappedString(text);
                    wrapped.setOffset(sa.get(i));
                    writer.write(bytesToRepresentableText(wrapped.getRotatedText()));
                    System.err.println(wrapped.getRotatedText());
                    writer.write("\n");
                }
                writer.write("\n\n");
                System.gc();
                //}
            } catch (IOException e) {
                e.printStackTrace();
            }
            return;
        }
        if ((argIndex = argList.indexOf("outputBWTMatrix")) != -1) {
            if (args.length < argIndex + 1) {
                System.err.println("Required format: outputBWTMatrix [ordering]");
                return;
            }
            System.err.println("Writing BWT matrix output");
            ArrayList<Byte> ordering = new ArrayList<>();
            String orderingString = args[argIndex + 1];
            if (orderingFromStringFormat(ordering, orderingString)) return;
            System.err.println(orderingBytesToRepresentableText(ordering));

            for (Byte c : text) {
                if (!ordering.contains(c)) {
                    System.err.println("Missing " + Bytes.byteToRepresentableHex(c) + " in ordering");
                }
            }

            BWT.Result result = BWT.transform(text, ordering, EnumSet.of(BWT.TransformOptions.Naive));
            text.append(result.getEndMarker());
            WrappedString wrapped = new WrappedString(text);
            for (int i = 0; i < wrapped.length(); i++) {
                wrapped.setOffset(result.getTransformRowIndex(i));
                System.out.println(bytesToRepresentableText(wrapped.getRotatedText()));
            }

            System.gc();
            return;
        }
        if ((argIndex = argList.indexOf("outputBWTString")) != -1) {
            if (args.length < argIndex + 1) {
                System.err.println("Required format: outputBWTString [ordering]");
                return;
            }
            ArrayList<Byte> ordering = new ArrayList<>();
            String orderingString = args[argIndex + 1];
            if (orderingFromStringFormat(ordering, orderingString)) return;
            System.err.println(orderingBytesToRepresentableText(ordering));

            for (Byte c : text) {
                if (!ordering.contains(c)) {
                    System.err.println("Missing " + Bytes.byteToRepresentableHex(c) + " in ordering");
                }
            }

            BWT.Result result = BWT.transform(text, ordering, EnumSet.of(BWT.TransformOptions.Naive));
            System.out.println("Transform for " + Bytes.byteArrayToRepresentableHex(text) + " and ordering " + Bytes.byteArrayToRepresentableHex(ordering));
            System.out.println(Bytes.byteArrayToRepresentableHex(result.getTransformedText()));
            return;
        }
        if (argList.contains("outputBzipOnly")) {
            this.outputBzipOnly = true;
        }
        if (argList.contains("usingOrderableSections")) {
            this.usingOrderableSections = true;
        }
        if (argList.contains("includebwtstrings")) {
            this.includebwtstrings = true;
        }
        if ((argIndex = argList.indexOf("allowLocalSearchOrdering")) != -1) {
            if (args.length < argIndex + 1) {
                System.err.println("Required format: allowLocalSearchOrdering [ordering name]");
                return;
            }

            if (this.localSearchAllowedOrderings == null) {
                this.localSearchAllowedOrderings = new ArrayList<>();
            }
            this.localSearchAllowedOrderings.add(args[argIndex + 1]);
        }
        if ((argIndex = argList.indexOf("localSearchStepLimit")) != -1) {
            if (args.length < argIndex + 1) {
                System.err.println("Required format: localSearchStepLimit [max steps]");
                return;
            }

            this.localSearchStepLimit = Integer.parseInt(args[argIndex + 1]);
        }

        if (this.usingOrderableSections) {
            WeightedOrderableSectionsBWT.run(text);
        } else if (this.outputBzipOnly && !this.runLocalSearch) {
            bzipOutput(text);
        } else if (argList.contains("FullTextBWTLandscape")) {
            int pos = argList.indexOf("FullTextBWTLandscape");
            runRandomSamplingLandscapeAnalysisFullTextBWT(argList.get(pos + 1), text);
        } else if (argList.contains("permutations")) {
            runPermutationBWTs(text);
        } else {
            runOrderingSelectionMethods(text);
        }
    }

    private void bzipOutput(Bytes text) {
        if (this.passedOrdering == null) {
            try {
                throw new Exception("Missing ordering");
            } catch (Exception e) {
                e.printStackTrace();
            }
        }

        Fitness.fitnessBzip(text, this.passedOrdering);
    }

    public static boolean orderingFromStringFormat(ArrayList<Byte> ordering, String orderingString) {
        if (orderingString.startsWith("[")) {
            orderingString = orderingString.substring(1);
        }
        if (orderingString.endsWith("]")) {
            orderingString = orderingString.substring(0, orderingString.length() - 1);
        }
        Matcher matcher = Pattern.compile("(?:(0x..|.)(?:, )?)+?").matcher(orderingString);
        while (matcher.find()) {
            byte b = 0;
            String match = matcher.group(1);
            if (match.startsWith("0x")) {
                if (match.length() == 2) {
                    System.err.printf("Format error for %s%n", match);
                    return true;
                }
                b = (byte) ((Character.digit(match.charAt(2), 16) << 4)
                        + Character.digit(match.charAt(3), 16));
            } else {
                if (match.length() > 1) {
                    System.err.printf("Format error for single byte %s%n", match);
                    return true;
                }
                b = (byte) match.charAt(0);
            }
            ordering.add(b);
        }
        return false;
    }

    private void runRandomSamplingLandscapeAnalysisFullTextBWT(String outputFile, Bytes inputData) {
        GZIPOutputStream gzFile = null;
        try {
            gzFile = new GZIPOutputStream(new FileOutputStream(outputFile));
        } catch (IOException e) {
            e.printStackTrace();
        }
        assert gzFile != null;
        BufferedWriter writer = new BufferedWriter(new OutputStreamWriter(gzFile, Charset.defaultCharset()));
        HashSet<Byte> alphabet = new HashSet<>();
        for (Byte b : inputData) {
            alphabet.add(b);
        }

        long beginTime = System.currentTimeMillis();
        final int numThreads = 12;
        //while (System.currentTimeMillis() - beginTime <= landscapeAnalysisMaxMilliSeconds) {
        final int numIters = 240_000;
        final int MAX_ITERS = numIters / numThreads;//6499308 / numThreads;
        for (int i = 0; i <= MAX_ITERS; i++) {
            ThreadPoolExecutor pool = (ThreadPoolExecutor) Executors.newFixedThreadPool(numThreads);
            class LandscapeRunnable implements Runnable {
                final ArrayList<Byte> ordering;
                int fitness;
                ArrayList<Integer> factors;

                public LandscapeRunnable(HashSet<Byte> alphabet) {
                    this.ordering = new ArrayList<>(alphabet);
                }

                @Override
                public void run() {
                    Collections.shuffle(ordering, RandomHelper.get());
                    MinimizerEA.FullTextBWTFactorsAndFitness ret = MinimizerEA.runFullTextBWT(ordering, inputData);
                    this.fitness = ret.fitness;
                    this.factors = new ArrayList<>();
                    for (Bytes bs : ret.factors) {
                        factors.add(bs.length());
                    }
                    System.gc();
                }
            }
            ArrayList<LandscapeRunnable> tasks = new ArrayList<>();
            if (i == MAX_ITERS) {
                for (int j = 0; j < numIters % numThreads; j++) {
                    LandscapeRunnable task = new LandscapeRunnable(new HashSet<>(alphabet));
                    pool.execute(task);
                    tasks.add(task);
                }
            } else {
                for (int j = 0; j < numThreads; j++) {
                    LandscapeRunnable task = new LandscapeRunnable(new HashSet<>(alphabet));
                    pool.execute(task);
                    tasks.add(task);
                }
            }
            pool.shutdown();
            try {
                boolean ok = pool.awaitTermination(Long.MAX_VALUE, TimeUnit.NANOSECONDS);
            } catch (InterruptedException e) {
                e.printStackTrace();
            }

            for (LandscapeRunnable task : tasks) {
                StringBuilder builder = new StringBuilder();
                builder.append(task.fitness);
                builder.append("\0");
                builder.append(Bytes.byteArrayToRepresentableHex(task.ordering));
                builder.append("\0");
                builder.append(task.factors);

                try {
                    writer.write(builder.toString());
                    writer.newLine();
                } catch (IOException e) {
                    e.printStackTrace();
                }
            }
            try {
                writer.flush();
            } catch (IOException e) {
                throw new RuntimeException(e);
            }
        }
        try {
            writer.close();
        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    private void runPermutationBWTs(Bytes text) {
        System.err.println("Permute");
        ArrayList<Byte> alphabet = new ArrayList<>();
        for (int i = 0; i < text.length(); i++) {
            if (!alphabet.contains(text.get(i))) {
                alphabet.add(text.get(i));
            }
        }
        int originalSize = text.length();

        final int numThreads = 3;
        ThreadPoolExecutor pool = (ThreadPoolExecutor) Executors.newFixedThreadPool(numThreads);
        class PermutationsRunnable implements Runnable {
            final ArrayList<Byte> ordering;
            public boolean completed = false;
            private Future<?> future;
            private ArrayList<Bytes> factoredFactors;
            private BWT.Result fullTransform;
            private ArrayList<BWT.Result> factoredTransforms;

            public PermutationsRunnable(ArrayList<Byte> alphabet) {
                this.ordering = new ArrayList<>(alphabet);
            }

            @Override
            public void run() {
                this.fullTransform = BWT.transform(text, this.ordering);

                this.factoredFactors = (new Duval()).factor(this.ordering, text);
                this.factoredTransforms = new ArrayList<>();
                for (Bytes factor : this.factoredFactors) {
                    this.factoredTransforms.add(BWT.transform(factor, this.ordering, EnumSet.of(BWT.TransformOptions.NonReversable)));
                }
                completed = true;
                System.gc();
            }

            public ArrayList<Bytes> getFactoredFactors() {
                return this.factoredFactors;
            }

            public ArrayList<Byte> getPermutation() {
                return this.ordering;
            }

            public BWT.Result getFullTransform() {
                return this.fullTransform;
            }

            public ArrayList<BWT.Result> getFactoredTransforms() {
                return this.factoredTransforms;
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

        Queue<PermutationsRunnable> tasks = new LinkedList<>();
        System.err.println(Bytes.byteToRepresentableHex(alphabet));
        ArrayList<ArrayList<Byte>> permutations = Heaps.getPermutedAlphabets(alphabet);
        for (ArrayList<Byte> permutation : permutations) {
            PermutationsRunnable task = new PermutationsRunnable(permutation);
            task.setFuture(pool.submit(task));
            tasks.add(task);
        }

        /*pool.shutdown();
        try {
            boolean ok = pool.awaitTermination(Long.MAX_VALUE, TimeUnit.NANOSECONDS);
        } catch (InterruptedException e) {
            e.printStackTrace();
        }

        for (PermutationsRunnable task : tasks) {
            ArrayList<Bytes> factors = task.getFactoredFactors();
            outputFitness(factors, task.getPermutation(), "permute", originalSize, new ArrayList<>(Collections.singleton(task.getFullTransform())));
            outputFitness(new ArrayList<>(Collections.singleton(text)), task.getPermutation(), "permuteFullText", originalSize, task.getFactoredTransforms());
            try {
                Thread.sleep(1);
            } catch (InterruptedException e) {
                //
            }
        }*/

        while (!tasks.isEmpty()) {
            assert tasks.peek() != null;
            try {
                tasks.peek().futureGet();
            } catch (ExecutionException | InterruptedException e) {
                e.printStackTrace();
            }
            assert tasks.peek() != null;
            if (tasks.peek().completed) {
                PermutationsRunnable task = tasks.remove();
                System.err.println(task.getPermutation());
                ArrayList<Bytes> factors = task.getFactoredFactors();
                outputFitness(factors, task.getPermutation(), "permute", originalSize, task.getFactoredTransforms());
                outputFitness(new ArrayList<>(Collections.singleton(text)), task.getPermutation(), "permuteFullText", originalSize, new ArrayList<>(Collections.singleton(task.getFullTransform())));
            }
            //System.gc();
        }
        pool.shutdownNow();


//        for (ArrayList<Byte> permutation : permutations) {
//            //System.out.println(">" + permutation);
//            ArrayList<Bytes> factors = (new Duval()).factor(permutation, text);
//            outputFitness(factors, permutation, "permute", originalSize);
//            System.gc();
//            outputFitness(new ArrayList<>(Collections.singleton(text)), permutation, "permuteFullText", originalSize);
//            System.gc();
//            try {
//                Thread.sleep(1);
//            } catch (InterruptedException e) {
//                //
//            }
//        }
    }

    private void runOrderingSelectionMethods(Bytes text) {
        ArrayList<Bytes> nonFactored = new ArrayList<>();
        nonFactored.add(text);
        Duval duval = new Duval();
        int originalSize = text.length();
        System.err.println("selectionMethods");

        if (this.runLocalSearch) {
            System.err.println("local search");
            LocalSearch localSearch = new LocalSearch(passedOrdering);
            if (this.outputBzipOnly) {
                localSearch.setBzipFitnessOnly();
            }
            localSearch.run(text, this.runEACrossoverBiasedStart, this.threadLocalSearch ? threadLocalSearchCount : 1,
                    this.localSearchIncludeInsertion, this.maxLocalSearchInsertionMovement,
                    this.randomiseNeighbourOrderInLocalSearch, this.localSearchTakeFirstReturnedValue,
                    this.localSearchIterationCount, this.localSearchExcludeExtras, this.excludeSwapLocalSearch,
                    this.runLocalSearchCrossover, this.changedTimeLimit ? this.eaFixedTimeNs : -1,
                    this.reverseNeighbourOrderInLocalSearch, this.localSearchRetainUnsuccessfulOrderings,
                    this.localSearchFirstAppearanceOnly, this.localSearchReverseSwapInsertNeighbourCheckOrder,
                    this.localSearchAllowedOrderings, this.localSearchStepLimit);
        } else {
            if (this.runFullTextOnly) {
                FlexiDuval.Result factoredResultFDA = FlexiDuval.factor(text);
                if (this.runEAAdjacency) {
                    System.err.println("full text adjacency");
                    outputFitnessForEAAdjacency(text, duval, originalSize, factoredResultFDA, false);
                } else {
                    System.err.println("full text crossover");
                    outputFitnessForEAPopulationCrossover(text, duval, originalSize, factoredResultFDA);
                }
            } else {
                System.err.println("factored");
                timerStart = System.nanoTime();
                FlexiDuval.Result factoredResultFDA = FlexiDuval.factor(text);
                //System.err.println(Runtime.getRuntime().freeMemory());
        /*System.out.println("-------------------------------------");
        PartialOrder po = new PartialOrder(true);
        ArrayList<String> zz = ModifiedDuval.factor(text, po);*/
                try {
                    outputFitness(factoredResultFDA.getFactors(), factoredResultFDA.getOrdering(), originalSize);
                } catch (IllegalArgumentException e) {
                    //
                }
                outputFitnessForFlattenedFDA(text, nonFactored, duval, originalSize, factoredResultFDA);
                outputFitnessForEAAdjacency(text, duval, originalSize, factoredResultFDA, true);
                outputFitnessForEATotalOrdering(text, duval, originalSize, factoredResultFDA);
                outputFitnessForEATotalOrderingAndInvalid(text, duval, originalSize, factoredResultFDA);
                outputFitnessForEAPopulationCrossover(text, duval, originalSize, factoredResultFDA);
            }

//        System.err.println(Runtime.getRuntime().freeMemory());
//
//        ArrayList<ArrayList<Character>> orderingsOptimisedUsingTheBWT = new ArrayList<>();
//        double factorLengthThreshold = text.length() / 100.0 * 10.0;
//        for (String factor : factoredResultFDA.getFactors()) {
//            if (factor.length() < factorLengthThreshold) {
//                continue;
//            }
//            ArrayList<Character> ordering = BWT.transform(factor, FDAFlattenedOrdering)
//                    .orderingRLEGreedilyApproximate(factoredResultFDA.getOrdering(), text);
//            orderingsOptimisedUsingTheBWT.add(ordering);
//            System.err.println(Runtime.getRuntime().freeMemory());
//        }
//        ArrayList<Character> consensusOfOptimisedBWTOrderings =
//                ConsensusString.consensus(orderingsOptimisedUsingTheBWT);
//        // these should be the same as the FDA factors
//        ArrayList<String> optimisedFactorsFromBWTOrderingsConsensus =
//                (new Duval()).factor(consensusOfOptimisedBWTOrderings, text.toCharArray());
//        if (!optimisedFactorsFromBWTOrderingsConsensus.equals(factoredResultFDA.getFactors())) {
//            try {
//                throw new Exception("");
//            } catch (Exception e) {
//                e.printStackTrace();
//            }
//        }
//
//        outputFitness(optimisedFactorsFromBWTOrderingsConsensus,
//                consensusOfOptimisedBWTOrderings,"ConsensusBWTOptimised");

            outputFitnessForControls(text, duval, originalSize);
        }
    }

    private void outputFitnessForControls(Bytes text, Duval duval, int originalSize) {
        timerStart = System.nanoTime();
        ArrayList<Byte> firstAppearance = new ArrayList<>();
        for (Byte c : text) {
            if (firstAppearance.contains(c)) {
                continue;
            }
            firstAppearance.add(c);
        }
        ArrayList<Bytes> factorsFirstAppearance = duval.factor(firstAppearance, text);
        outputFitness(factorsFirstAppearance, firstAppearance,
                "firstAppearance", duval.factorVals, originalSize, null);
        //outputFitness(nonFactored, firstAppearance, "FirstAppearanceNoFactoring", null);

        // we should also have a baseline to compare with, so do deflate on it's own and also with the roman alphabet

        timerStart = System.nanoTime();
        firstAppearance.sort(Byte::compareUnsigned);
        ArrayList<Bytes> factorsRomanAlphabet = duval.factor(firstAppearance, text);
        outputFitness(factorsRomanAlphabet, firstAppearance, "romanAlphabet", duval.factorVals, originalSize,
                null);
        //outputFitness(nonFactored, firstAppearance, "RomanAlphabetNoFactoring");

        timerStart = System.nanoTime();
        /*ByteArrayOutputStream os = new ByteArrayOutputStream();
        try {
            DeflateCompressorOutputStream dos = new DeflateCompressorOutputStream(os);
            dos.write(text.getBytes(StandardCharsets.UTF_8));
            dos.finish();
        } catch (IOException ioException) {
            ioException.printStackTrace();
        }*/
        ArrayList<Bytes> textFactors = new ArrayList<>();
        textFactors.add(text);
        System.out.print("RLEWithoutBWT\0");
        printFitnessResults(Fitness.fitnessRLE(text), textFactors, "",
                null, null, originalSize);
    }

    private void outputFitnessForEAPopulationCrossover(Bytes text, Duval duval, int originalSize, FlexiDuval.Result factoredResultFDA) {
        timerStart = System.nanoTime();
        MinimizerEA ea4 = new MinimizerEA(factoredResultFDA.getOrdering(), text, (this.runEACrossoverForLongFixedTime ? eaFixedTimeNs : -1), this.usePolyploidalEAIndividuals);
        ArrayList<Byte> eaCrossoverOrdering;
        ArrayList<Bytes> eaFactorsCrossover;
        if (this.runFullTextOnly) {
            if (this.runFullTextWithLocalSearch) {
                System.err.println("with local search");
                eaCrossoverOrdering = ea4.runPopulationCrossoverWithWholeTextBWTAndLocalSearchBursts(1000,
                        runEACrossoverBiasedStart, writeEAOverTimeData,
                        this.threadLocalSearch ? this.threadLocalSearchCount : 1);
            } else {
                System.err.println("normal ea pop crossover");
                eaCrossoverOrdering = ea4.runPopulationCrossoverWithWholeTextBWT(1000, runEACrossoverBiasedStart, writeEAOverTimeData);
            }
            eaFactorsCrossover = new ArrayList<>(Collections.singleton(text));
        } else {

            eaCrossoverOrdering = ea4.runPopulationCrossover(1000, runEACrossoverBiasedStart, writeEAOverTimeData);
            eaFactorsCrossover = duval.factor(eaCrossoverOrdering, text);
        }
        ArrayList<ExtraValue<?>> ea4Extras = null;
        if (writeEAOverTimeData) {
            ea4Extras = new ArrayList<>();
            ea4Extras.add(new ExtraValue<>("over_time_best_order", ea4.getBestOrderOverTime().toString()));
            ea4Extras.add(new ExtraValue<>("over_time_best_fitness", ea4.getBestFitnessOverTimeCompressed().toString()));
            if (ea4.getPopulationOverTime() != null) {
                ea4Extras.add(new ExtraValue<>("population_over_time", ea4.getPopulationOverTime().toString()));
            }
        }
        outputFitness(eaFactorsCrossover, eaCrossoverOrdering, "EACrossover",
                duval.factorVals, ea4Extras, originalSize);
        ea4 = null;
        System.gc();
    }

    private void outputFitnessForEATotalOrderingAndInvalid(Bytes text, Duval duval, int originalSize, FlexiDuval.Result factoredResultFDA) {
        timerStart = System.nanoTime();
        MinimizerEA ea3 = new MinimizerEA(factoredResultFDA.getOrdering(), text, (this.runEAForLongFixedTime ? eaFixedTimeNs : -1), this.usePolyploidalEAIndividuals);
        ArrayList<Byte> eaOptimisedOrdering3 = ea3.runTotalOrdering(1000, true, writeEAOverTimeData);
        ArrayList<Bytes> eaFactors3 = duval.factor(eaOptimisedOrdering3, text);
        outputFitness(eaFactors3, eaOptimisedOrdering3, "FlattenedEAFromFDAMovingTotalOrderIncludingInvalid",
                duval.factorVals, originalSize);
        ea3 = null;
        /*outputFitness(nonFactored, eaOptimisedOrdering3, "FlattenedEAFromFDAMovingTotalOrderIncludingInvalidNoFactoring");*/

        System.err.println(Runtime.getRuntime().freeMemory());
        System.gc();
        System.err.println(Runtime.getRuntime().freeMemory());
    }

    private void outputFitnessForEATotalOrdering(Bytes text, Duval duval, int originalSize, FlexiDuval.Result factoredResultFDA) {
        timerStart = System.nanoTime();
        MinimizerEA ea2 = new MinimizerEA(factoredResultFDA.getOrdering(), text, (this.runEAForLongFixedTime ? eaFixedTimeNs : -1), this.usePolyploidalEAIndividuals);
        ArrayList<Byte> eaOptimisedOrdering2 = ea2.runTotalOrdering(1000, false, writeEAOverTimeData);
        ArrayList<Bytes> eaFactors2 = duval.factor(eaOptimisedOrdering2, text);
        outputFitness(eaFactors2, eaOptimisedOrdering2, "FlattenedEAFromFDAMovingTotalOrder",
                duval.factorVals, originalSize);
        ea2 = null;
        /*outputFitnessMTF(eaFactors2, eaOptimisedOrdering2, "FlattenedEAFromFDAMovingTotalOrderAndMTF");
        outputFitness(nonFactored, eaOptimisedOrdering2, "FlattenedEAFromFDATotalOrderNoFactoring");*/

        System.err.println(Runtime.getRuntime().freeMemory());
        System.gc();
        System.err.println(Runtime.getRuntime().freeMemory());
    }

    private void outputFitnessForEAAdjacency(Bytes text, Duval duval, int originalSize, FlexiDuval.Result factoredResultFDA, boolean factoredFitness) {
        timerStart = System.nanoTime();
        MinimizerEA ea = new MinimizerEA(factoredResultFDA.getOrdering(), text, (this.runEAForLongFixedTime ? eaFixedTimeNs : -1), this.usePolyploidalEAIndividuals);
        ArrayList<Byte> eaOptimisedOrdering = ea.runAdjacency(1000, writeEAOverTimeData, factoredFitness);
        ArrayList<Bytes> eaFactors = duval.factor(eaOptimisedOrdering, text);
        ArrayList<ExtraValue<?>> ea4Extras = null;
        if (writeEAOverTimeData) {
            ea4Extras = new ArrayList<>();
            ea4Extras.add(new ExtraValue<>("over_time_best_order", ea.getBestOrderOverTime().toString()));
            ea4Extras.add(new ExtraValue<>("over_time_best_fitness", ea.getBestFitnessOverTimeCompressed().toString()));
            if (ea.getPopulationOverTime() != null) {
                ea4Extras.add(new ExtraValue<>("population_over_time", ea.getPopulationOverTime().toString()));
            }
        }
        outputFitness(eaFactors, eaOptimisedOrdering, "FlattenedEAFromFDA",
                duval.factorVals, ea4Extras, originalSize);
        ea = null;
        /*outputFitness(nonFactored, eaOptimisedOrdering, "FlattenedEAFromFDANoFactoring");*/
        System.err.println(Runtime.getRuntime().freeMemory());
        System.gc();
        System.err.println(Runtime.getRuntime().freeMemory());
    }

    private void outputFitnessForFlattenedFDA(Bytes text, ArrayList<Bytes> nonFactored, Duval duval, int originalSize, FlexiDuval.Result factoredResultFDA) {
        ArrayList<Byte> FDAFlattenedOrdering = factoredResultFDA.getOrdering().flatten();
        ArrayList<Bytes> flattenedFDAFactors = duval.factor(FDAFlattenedOrdering, text);
        outputFitness(flattenedFDAFactors, FDAFlattenedOrdering, "FlattenedFDA", originalSize);
        outputFitness(nonFactored, FDAFlattenedOrdering, "FlattenedFDANoFactoring", originalSize);
        if (!flattenedFDAFactors.equals(factoredResultFDA.getFactors())) {
            try {
                throw new Exception("");
            } catch (Exception e) {
                e.printStackTrace();
            }
        }
        //System.err.println(Runtime.getRuntime().freeMemory());
    }

    private void outputFitnessMTF(ArrayList<Bytes> factors, ArrayList<Byte> ordering, String method, int originalSize) {
        /*int fitness = 0;
        LinkedList<Byte> mtfOrdering = new LinkedList<>(ordering);
        for (Bytes factor : factors) {
            fitness += Fitness.fitnessRLE(
                MoveToFront.transform(
                        BWT.transform(factor, ordering).getTransformedText(), mtfOrdering
                )
            );
        }
        System.out.print(method + "\0");
        printFitnessResults(fitness, factors, orderingBytesToRepresentableText(ordering),
                null, null, originalSize);*/
    }

    private void outputFitness(ArrayList<Bytes> factors, ArrayList<Byte> ordering, String method, int originalSize) {
        outputFitness(factors, ordering, method, null, originalSize, null);
    }

    private void outputFitness(ArrayList<Bytes> factors, ArrayList<Byte> ordering, String method, int originalSize,
                               ArrayList<BWT.Result> transformeds) {
        outputFitness(factors, ordering, method, null, originalSize, transformeds);
    }

    private void outputFitness(ArrayList<Bytes> factors, ArrayList<Byte> ordering,
                               String method, ArrayList<Duval.FactorVals> factorVals, int originalSize) {
        outputFitness(factors, ordering, method, factorVals, null, originalSize, null);
    }

    private void outputFitness(ArrayList<Bytes> factors, ArrayList<Byte> ordering,
                               String method, ArrayList<Duval.FactorVals> factorVals, int originalSize,
                               ArrayList<BWT.Result> transformeds) {
        outputFitness(factors, ordering, method, factorVals, null, originalSize, transformeds);
    }

    private void outputFitness(ArrayList<Bytes> factors, ArrayList<Byte> ordering,
                               String method, ArrayList<Duval.FactorVals> factorVals, ArrayList<ExtraValue<?>> extras,
                               int originalSize) {
        outputFitness(factors, ordering, method, factorVals, extras, originalSize, null);
    }

    private void outputFitness(ArrayList<Bytes> factors, ArrayList<Byte> ordering,
                               String method, ArrayList<Duval.FactorVals> factorVals, ArrayList<ExtraValue<?>> extras,
                               int originalSize, ArrayList<BWT.Result> transformeds) {
        int fitness = 0;
        int index = 0;
        for (Bytes factor : factors) {
            BWT.Result transformed;
            if (transformeds != null) {
                transformed = transformeds.get(index);
            } else {
                transformed = BWT.transform(factor, ordering);
            }
            fitness += Fitness.fitnessRLE(transformed);
            //fitness += fitnessDeflate(BWT.transform(factor, ordering));
            if (this.includebwtstrings && factors.size() == 1) {
                if (extras == null) {
                    extras = new ArrayList<>();
                }
                extras.add(new ExtraValue<>("bwt_string", Bytes.byteArrayToRepresentableHex(transformed.getTransformedText())));
            }
            index += 1;
        }
        System.out.print(method + "\0");
        printFitnessResults(fitness, factors, orderingBytesToRepresentableText(ordering),
                factorVals, extras, originalSize);
    }

    private String bytesToRepresentableText(Bytes bytes) {
        ArrayList<String> building = new ArrayList<>();
        for (Byte b : bytes) {
            building.add(Bytes.byteToRepresentableHex(b));
        }
        return building.toString();
    }

    private String orderingBytesToRepresentableText(ArrayList<Byte> ordering) {
        // there might be unrepresentable bytes or chars from utf which were broken over several bytes during the bwt
        // so we can't combine them in the ordering string. Represent the ascii bytes as chars and hex for the remaining
        ArrayList<String> building = new ArrayList<>();

        for (Byte b : ordering) {
            building.add(Bytes.byteToRepresentableHex(b));
        }

        return building.toString();
    }

    private void outputFitness(ArrayList<Bytes> factors, Ordering ordering, int originalSize) {
        int fitness = 0;
        for (Bytes factor : factors) {
            BWT.Result bwt = BWT.transform(factor, ordering);
            //System.err.println(bwt.getTransformedText().length());
            fitness += Fitness.fitnessRLE(bwt);
            //fitness += fitnessDeflate(BWT.transform(factor, ordering));
        }
        System.out.print("FDA\0");
        printFitnessResults(fitness, factors, ordering.toString(), null, null, originalSize);
    }

    private int fitnessDeflate(BWT.Result transform) {
        ByteArrayOutputStream os = new ByteArrayOutputStream();
        try {
            DeflateCompressorOutputStream dos = new DeflateCompressorOutputStream(os);
            dos.write(transform.getTransformedText().toArray());
            dos.finish();
        } catch (IOException ioException) {
            ioException.printStackTrace();
        }

        return os.size();
    }

    private String replaceSpecialCharacters(String input) {
        ArrayList<Character> chars = new ArrayList<>();
        chars.add('\0');
        chars.add('\n');

        StringBuilder sb = new StringBuilder();
        for (char c : input.toCharArray()) {
            if (chars.contains(c) || Character.isISOControl(c)) {
                sb.append("\\");
                sb.append(Integer.toHexString(c));
            } else {
                sb.append(c);
            }
        }

        return sb.toString();
    }

    private static class ExtraValue<T extends String> {
        String name;
        T value;

        public ExtraValue(String name, T value) {
            this.name = name;
            this.value = value;
        }
    }

    private void printFitnessResults(int fitness, ArrayList<Bytes> factors,
                                     String ordering, ArrayList<Duval.FactorVals> factorVals,
                                     ArrayList<ExtraValue<?>> extras, int originalSize) {
        long timerEnd = System.nanoTime();
        StringBuilder sb = new StringBuilder();

        int length = factors.size();
        for (int i = 0; i < length; i++) {
            sb.append(factors.get(i).length());
            if (i != length - 1) {
                sb.append(",");
            }
        }
        sb.append('\0');

        sb.append(replaceSpecialCharacters(ordering));
        sb.append('\0');

        sb.append(fitness);
        sb.append('\0');

        sb.append(timerEnd - timerStart);
        sb.append('\0');

        sb.append(factorVals);
        sb.append('\0');

        sb.append(originalSize);

        if (extras != null) {
            for (ExtraValue<?> extra : extras) {
                sb.append('\0')
                        .append(extra.name)
                        .append('@')
                        .append(extra.value);
            }
        }

        System.out.println(sb);
    }

    private void printTransform(BWT.Result result) {
        BWT.PartialSuffixArray sa = result.suffixArray();
        for (int i = 0; i < sa.size(); i++) {
            Bytes text = BWT.reverse(result);
            text.append((byte) '$');
            WrappedString wrapped = new WrappedString(text);
            wrapped.setOffset(sa.get(i));
            System.out.println(bytesToRepresentableText(wrapped.getRotatedText()));
        }
    }

    public static void main(String[] args) {
        /*Bytes t = new Bytes("AAACAAGTAAACAAGAAAGTAAACTAAACAT");
        BWT.Result result = BWT.transform(t);
        System.out.println(result.getTransformedText().toRepresentableHex());
        System.out.println(Bytes.byteToRepresentableHex(result.getOrdering().getTotalOrdering()));*/

        /*ArrayList<Byte> ordering = new ArrayList<>();
        String orderingString = "0x20, T, a, f, g, h, b, j, i, k, c, t, m, o, p, d, q, r, l, n, u, e, w, v, x, y, z";
        orderingFromStringFormat(ordering, orderingString);

        result = BWT.transform(t, ordering);
        System.out.println(result.getTransformedText().toRepresentableHex());
        System.out.println(Bytes.byteToRepresentableHex(result.getOrdering().getTotalOrdering()));*/

        (new ApplicationMinimizationFDA()).run(args);
    }
}
