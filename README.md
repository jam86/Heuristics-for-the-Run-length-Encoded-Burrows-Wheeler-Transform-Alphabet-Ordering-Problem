# Heuristics for the run-length encoded Burrows–Wheeler transform alphabet ordering problem


Licence code as Apache-2.0. Data as [CC BY-SA 4.0](https://creativecommons.org/licenses/by-sa/4.0/).


## Dataset

We used the [Canterbry corpus](https://corpus.canterbury.ac.nz/descriptions/).


We also use 150 E. Coli genomes from NCBI. These are listed in
cantrbry/exhaustive search/ecoli combined from refseq/combined_150_info.txt.


## Compiling

See BWT/README.md for details on required libraries.

Download [Duval.java](https://github.com/thomasamills/LyndonEvolve/blob/e1612f235196a14d38057c6558af8074ed29bec4/src/thomas/mills/lyndon/factorization/Duval.java)
to BWT/src and apply the patch in that directory.

Eg: `patch Duval.java Duval.java.patch -o Duval.java`

Create a jar file named minimizationFDA.jar with
ApplicationMinimizationFDA.java:main as the entrypoint.

A copy of the SAIS algorithm by Yuta Mori is provided in src/Sais.java.
This is now unavailable, licenced MIT.


## Table 1

See the README in cantrbry/exhaustive search/ecoli combined from refseq
for details.


## Random samples

See cantrbry/random samples/README for details on collecting data

The directory cantrbry/local search laptop only/ for the remark in
section 5.1 about the running time for alice

### Figure 1

See cantrbry/random samples/README.
Run cantrbry/random samples/cantrbry/plot.sh.
Plots are then in the plots directory (no-minima version).


### Table 3

Run cantrbry/random samples/cantrbry/plot.sh.
Use make_table.py to create the tex from percentage_diff.json.


## Local search

See cantrbry/local search seeded/jobs for running examples.
The randomly chosen seed was 8154982700330878.
See cantrbry/local search seeded/list of 10k run only files, this
contains the list of all files we did not run for longer than 10k
function evaluations.

### Figure 2

Run cantrbry/local search seeded/cantrbry/plot.sh. The plot is then
all_start_percentage_change.png in the same directory.


### Figure 3

As with Figure 1. In the same directory as that plot, see the 
combined versions.


### Table 4

Collect data using the compiled jar from BWT directory.

Run cantrbry/local search seeded/cantrbry/plot.sh.
The cantrbry-seed directory in the same directory now contains
combined_min_vals.json. Create the tex using make_table.py.


### Operator comparison

Run cantrbry/local search seeded/cantrbry/plot_all.py
(edit to set directories) or
cantrbry/local search seeded/cantrbry/plot.sh alone.

#### Figures 4, 5

Run cantrbry/local search seeded/cantrbry/plot.sh.

See cantrbry/local search seeded/cantrbry-seed/plots for the figures.
See cantrbry/local search seeded/cantrbry-seed/comparison_plots for
Figure 5.


#### Table 5

Run cantrbry/random samples/cantrbry/plot.sh.
See cantrbry/random samples/time_to_better_than_random.sh for the data.
Use make_table.py to create the tex.

#### Table 6

Run cantrbry/local search seeded/plot.sh.
See improvements_per_run.json in the cantrbry-seed and
cantrbry-insert-seed directories. We combine data from these files
to create the table. Only the ASCII (Roman alphabet) row is used.

Collect the random sample column by running
cantrbry/random samples/random_sample_data_to_text.py.
Sort the data in the converted directory in the same directory and take
the number of successive improvements.


### Initialization comparison

#### Figure 6

Run cantrbry/local search seeded/cantrbry/plot_all.py.
See the comparison directory in the same directory for the figures.

#### Figures 7, 8

Run cantrbry/local search seeded/plot_combined.sh.
See combined_plots in the same directory for the figures.


