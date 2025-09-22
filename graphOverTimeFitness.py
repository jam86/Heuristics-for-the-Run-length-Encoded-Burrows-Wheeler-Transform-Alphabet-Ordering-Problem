#!/usr/bin/python3

import os
import sys
import csv
import gzip
import matplotlib.pyplot as plt
import re
import numpy as np
import gc
import statistics
import json
from scipy import stats as scistats
import math

noAvgPlot = False
limitPlotNumLines = False
plotFileSize = False
plot_range_instead_stdev = False

font = {#'family' : 'normal',
        #'weight' : 'bold',
        'size'   : 12}

import matplotlib
matplotlib.rc('font', **font)
matplotlib.use('Agg')

def _load_random_sample(path):
    fitness_random_samples = []
    with open(path, "rb") as f:
        with gzip.open(f, "rt") as gz: #, thread=os.cpu_count()) as gz:
            for line in gz:
                line = line.split('\0')
                #print(line)
                fitness_random_samples.append(int(line[0].replace(".0", "")))
    return fitness_random_samples

class Plotter(object):
    def plot(self, fitness_vals, title_part, save_path_part, filesize=None, plotPercentageChange=False, randomSamplesBestLine=None):
        plt.clf()
        plt.figure(figsize=(8, 6), dpi=300)
        showKeys = False
        if isinstance(fitness_vals, dict):
            all_run_vals = {}
            max_run_len = 0
            special_run_vals = {}
            lens = {}
            numLines = 0
            maxLines = 4000
            for k, v in fitness_vals.items():
                if limitPlotNumLines and numLines == maxLines:
                    break

                style = "-"
                if k.startswith("Run FDA"):
                    k = "FDA"
                    style = "--"
                elif k.startswith("Run First"):
                    k = "First appearence"
                    style = "--"
                elif k.startswith("Run Least"):
                    k = "Least freq first"
                    style = "--"
                elif k.startswith("Run Most"):
                    k = "Most freq first"
                    style = "--"
                elif k.startswith("Run Vowel"):
                    k = "Vowels First"
                    style = "--"
                elif k.startswith("Run Roman"):
                    k = "ASCII Alphabet"
                    style = "--"
                elif k.startswith("Run ChapinTate"):
                    k = "Chapin Tate"
                    style = "--"
                elif k.startswith("Run InverseChapinTate"):
                    k = "Inverse Permutation Chapin Tate"
                    style = "--"
                elif not noAvgPlot:
                    if plotPercentageChange:
                        all_run_vals[k] =  [(float(x) - filesize) / filesize * 100.0 for x in v]
                    else:
                        all_run_vals[k] = v
                    l = len(v)
                    if l > max_run_len:
                        max_run_len = l
                    lens[k] = l
                    continue
                numLines += 1
                prevV = None
                """for x in v:
                    if prevV is not None:
                        if x > prevV:
                            raise Exception("%d > %d in %s" % (x, prevV, k))
                    prevV = x"""
                if plotPercentageChange:
                    v = [(float(x) - filesize) / filesize * 100.0 for x in v]
                plt.plot(range(len(v)), v, label=k, linestyle=style)
                gc.collect()

            if filesize is not None and not plotPercentageChange:
                plt.plot(range(max_run_len + 1), [filesize] * (max_run_len + 1), label="Original filesize", linestyle="--")

            if not noAvgPlot:
                # need a no avg plot too for the crossover local search
                average_values = []
                lower_bound = []
                upper_bound = []
                for i in range(max_run_len + 1):
                    index_vals = []
                    for k, v in all_run_vals.items():
                        lenv = lens[k]
                        if i < lenv:
                            index_vals.append(v[i])
                        else:
                            index_vals.append(v[lenv - 1:][0])
                    if len(index_vals) == 0:
                        print("No index vals")
                        return
                    mean = np.mean(index_vals)
                    average_values.append(mean)
                    stdev = np.std(index_vals)
                    range_label = "Standard deviation of random runs"
                    if plot_range_instead_stdev:
                        upper_bound.append(max(index_vals))
                        lower_bound.append(min(index_vals))
                        range_label = "Range of random runs"
                    else:
                        lower_bound.append(mean - stdev)
                        upper_bound.append(mean + stdev)
                plt.plot(range(max_run_len + 1), average_values, lw=2,
                         label="Mean random run (%d) fitness" % len(all_run_vals.keys()), color='green')
                plt.fill_between(range(max_run_len + 1), lower_bound, upper_bound, facecolor='lime', alpha=0.5,
                                 label=range_label) #label="__nolabel__")
                
                plt.fill_between(range(max_run_len + 1), upper_bound, average_values,
                                 where=np.array(average_values) > np.array(upper_bound),
                                 facecolor='green',
                                 alpha=0.5)

            showKeys = True
        else:
            if plotPercentageChange:
                fitness_vals = [(float(x) - filesize) / filesize * 100.0 for x in fitness_vals]
            plt.plot(range(len(fitness_vals)), fitness_vals)
        plt.xlabel("Steps (function evaluations)", fontsize=16)
        if plotPercentageChange:
            plt.ylabel("Percentage change in file size", fontsize=16)
        else:
            plt.ylabel("Fitness")
        #"Fitness over time\n" + 
        plt.title(title_part, fontsize=16)
        
        if randomSamplesBestLine is not None:
            fitness_vals_keys = list(fitness_vals.keys())
            num_vals = len(fitness_vals[fitness_vals_keys[0]])
            plt.plot(range(num_vals), [randomSamplesBestLine] * num_vals, label="Best random sample", linestyle="dotted")
        
        if showKeys:
            plt.legend()
        ax = plt.gca()
        ax.ticklabel_format(axis="x", style="plain")
        plt.tight_layout()
        gc.collect()
        plt.savefig(os.path.join(sys.argv[3], save_path_part), dpi=300)
        plt.savefig(os.path.join(sys.argv[3], save_path_part + ".png"), dpi=300)


def make_stats(fitness_vals):
    try:
        mx = max(fitness_vals)
    except:
        mx = None
    try:
        mn = min(fitness_vals)
    except:
        mn = None
    return {
        "mean": np.mean(fitness_vals),
        "std": np.std(fitness_vals),
        "median div": scistats.median_abs_deviation(fitness_vals, scale="normal"),
        "max": mx,
        "min": mn,
        "median": statistics.median(fitness_vals),
        "mode": statistics.mode(fitness_vals)
    }


def calculate_alphabet_size(path):
    with open(path, "rb") as f:
        alphabet = []
        while (byte := f.read(1)):
            if byte not in alphabet:
                alphabet.append(byte)
        return len(alphabet)


if __name__ == "__main__":
    if len(sys.argv) < 6:
        print(
            "Usage: %s [output.csv.gz/local search .txt] [original data directory] [output graph base] [graph name] [random sample dir] [options (optional)]" % (
            sys.argv[0]))
        exit()

    plotPercentageChange = False
    print(sys.argv[1])
    if len(sys.argv) > 5:
        for x in sys.argv[6:]:
            if x in "aA":
                noAvgPlot = True
            elif x in "lL":
                limitPlotNumLines = True
            elif x in "fF":
                plotFileSize = True
            elif x in "cC":
                plotPercentageChange = True
                plotFileSize = True
            elif x in "rR":
                plot_range_instead_stdev = True
                print("Plotting range instead of stdev")
    
    stats = {}
    step_stats = {}
    local_minima_steps_stats = {}
    percent_change_size_stats = {}
    if not sys.argv[1].endswith(".csv.gz"):
        if sys.argv[1].endswith(".json"):
            exit(1)
        with open(sys.argv[1], "r") as f:
            fname = os.path.basename(sys.argv[1])
            original_data_path = os.path.join(sys.argv[2], fname)
            if os.path.exists(original_data_path):
                filesize = os.path.getsize(original_data_path)
                alphabet_size = calculate_alphabet_size(original_data_path)
            else:
                print("No original data for {}".format(fname))
                exit(1)
            
            min_random_sample = None
            orig_base_name = os.path.basename(sys.argv[1])
            random_sample_path = os.path.join(sys.argv[5], "cantrbry.csv.gz-{}.dat.gz".format(orig_base_name))
            random_sample_data = _load_random_sample(random_sample_path)
            for sample in random_sample_data:
                if min_random_sample is None or sample < min_random_sample:
                    min_random_sample = sample
            if min_random_sample is not None:
                min_random_sample = (float(min_random_sample) - filesize) / filesize * 100.0

            ysDict = {}
            ys = []
            prevRun = ""
            prevValue = None
            times = []
            steps = []
            steps_to_local_minima = []
            countedSteps = 0
            num_improvements = 0
            improvements_by_run = {}
            counted_steps_by_run = {}
            for line in f:
                if line.startswith("Run"):
                    if prevRun != "":
                        ysDict[prevRun] = ys
                        improvements_by_run[prevRun] = num_improvements
                        counted_steps_by_run[prevRun] = countedSteps
                        num_improvements = 0
                    prevRun = line
                    ys = []
                    prevValue = None
                    countedSteps = 0
                elif line.startswith("* "):
                    ys += ([prevValue] * int(line[2:]))
                    countedSteps += int(line[2:])
                elif line.startswith("Total "):
                    match = re.match("Total ([0-9]+) steps, ([0-9]+)ns", line)
                    step = int(match.group(1))
                    steps.append(step)
                    times.append(int(match.group(2)))
                    steps_to_local_minima.append(countedSteps)
                # the end of each run will show as missing steps since we don't write the final neighbourhood search failures in each run
                # if step > countedSteps:
                #    print("Missing %d ending steps" % (step - countedSteps))
                else:
                    match = re.match("\[(.*)\]: ([\d]+)", line)
                    try:
                        next_val = int(match.group(2))
                    except:
                        break
                    
                    if prevValue is None or next_val < prevValue:
                        num_improvements += 1
                        
                    prevValue = next_val
                    ys.append(prevValue)
                    countedSteps += 1
            if prevRun != "":
                ysDict[prevRun] = ys
                improvements_by_run[prevRun] = num_improvements
                counted_steps_by_run[prevRun] = countedSteps

            avgSteps = np.mean(steps)
            avgTime = np.mean(times) / float(1e9) / 60
            avgTimePerSteps = []
            for i in range(len(steps)):
                avgTimePerSteps.append(times[i] / float(steps[i]))
            avgTimePerStep = np.mean(avgTimePerSteps) / float(1e6)
            if math.isnan(avgSteps) or math.isnan(avgTime) or math.isnan(avgTimePerStep):
                avgSteps = 0
                avgTime = 0
                avgTimePerStep = 0
            plotter = Plotter()
            plotter.plot(ysDict, sys.argv[4], "%s.eps" % (os.path.basename(sys.argv[1])), filesize if plotFileSize else None,
                 plotPercentageChange, randomSamplesBestLine=min_random_sample)
            del plotter
            gc.collect()

            overall_min_k = None
            overall_min_val = None
            min_threshold_check_steps = [1000, 5000]
            min_threshold_data = {}
            min_vals = []
            random_start_names = []
            for i in range(20):
                random_start_names.append("Run " + str(i))
            for k, vs in ysDict.items():
                min_v = min(vs)
                min_vals.append(min_v)
                
                min_check_val = None
                for i in range(len(vs)):
                    if min_check_val is None or min_check_val > vs[i]:
                        min_check_val = vs[i]
                    for x in min_threshold_check_steps:
                        if i == x:
                            if i not in min_threshold_data.keys() or min_threshold_data[i][0] > min_check_val:
                                starts_with_random = False
                                for name in random_start_names:
                                    if k.startswith(name):
                                        starts_with_random = True
                                        break
                                if starts_with_random:
                                    new_k = "Random initialization"
                                else:
                                    pos = k.find(":")
                                    new_k = k[:pos]
                                    new_k = new_k.replace("Run ", "")

                                print("{} -> {}".format(k, new_k))
                                min_threshold_data[i] = (min_check_val, new_k)
                    if i == max(min_threshold_check_steps):
                        break
                
                if overall_min_val is None or overall_min_val > min_v:
                    overall_min_val = min_v

                    starts_with_random = False
                    for name in random_start_names:
                        if k.startswith(name):
                            starts_with_random = True
                            break
                    if starts_with_random:
                        new_k = "Random initialization"
                    else:
                        pos = k.find(":")
                        new_k = k[:pos]
                        new_k = new_k.replace("Run ", "")

                    print("{} -> {}".format(k, new_k))
                    overall_min_k = new_k
            try:
                os.mkdir(os.path.join(sys.argv[3], "min_vals"))
            except FileExistsError:
                pass
            with open(os.path.join(sys.argv[3], "min_vals", os.path.basename(sys.argv[1]) + ".json"), "w") as f:
                f.write(json.dumps({
                    os.path.basename(sys.argv[1]): {
                       "min_val": overall_min_val,
                       "min_run": overall_min_k
                    }
                }, sort_keys=True, indent=4))
            
            for k, v in min_threshold_data.items():
                try:
                    os.mkdir(os.path.join(sys.argv[3], "min_vals_{}".format(k)))
                except FileExistsError:
                    pass
                with open(os.path.join(sys.argv[3], "min_vals_{}".format(k), os.path.basename(sys.argv[1]) + ".json"), "w") as f:
                    f.write(json.dumps({
                        os.path.basename(sys.argv[1]): {
                            "min_val_{}".format(k): v[0],
                            "min_run_{}".format(k): v[1]
                        }
                    }, sort_keys=True, indent=4))
            
            try:
                os.mkdir(os.path.join(sys.argv[3], "min_vals_percent"))
            except FileExistsError:
                pass
            with open(os.path.join(sys.argv[3], "min_vals_percent", os.path.basename(sys.argv[1]) + ".json"), "w") as f:
                overall_min_val_percent = (float(overall_min_val) - filesize) / filesize * 100.0
                
                f.write(json.dumps({
                    os.path.basename(sys.argv[1]): {
                       "min_val": overall_min_val_percent,
                       "min_run": overall_min_k
                    }
                }, sort_keys=True, indent=4))
            
            for k, v in min_threshold_data.items():
                min_val, min_run = v
                min_val = (float(min_val) - filesize) / filesize * 100.0
                
                try:
                    os.mkdir(os.path.join(sys.argv[3], "min_vals_percent_{}".format(k)))
                except FileExistsError:
                    pass
                with open(os.path.join(sys.argv[3], "min_vals_percent_{}".format(k), os.path.basename(sys.argv[1]) + ".json"), "w") as f:
                    f.write(json.dumps({
                        os.path.basename(sys.argv[1]): {
                            "min_val_{}".format(k): min_val,
                            "min_run_{}".format(k): min_run
                        }
                    }, sort_keys=True, indent=4))
            
            stats[sys.argv[1]] = {**make_stats(min_vals), **{"alphabet size": alphabet_size}}
            step_stats[sys.argv[1]] = make_stats(steps)
            local_minima_steps_stats[sys.argv[1]] = make_stats(steps_to_local_minima)
            percent_change_size_stats[sys.argv[1]] = make_stats(
                [(float(x) - filesize) / filesize * 100.0 for x in min_vals])
            
            try:
                os.mkdir(os.path.join(sys.argv[3], "improvements_per_run"))
            except FileExistsError:
                pass
            with open(os.path.join(sys.argv[3], "improvements_per_run", os.path.basename(sys.argv[1]) + ".json"), "w") as f:
                f.write(json.dumps({
                    os.path.basename(sys.argv[1]): {
                        "improvements_per_run": improvements_by_run,
                        "counted_steps_per_run": counted_steps_by_run
                    }
                }, sort_keys=True, indent=4))
    else:
        csv.field_size_limit(sys.maxsize)
        with open(sys.argv[1], "rb") as f:
            with gzip.open(f, "rt") as gz:
                reader = csv.reader(gz)
                # file, method, factor_lengths, ordering, fitness, ns_time, factor_split_vals, original_size, ...extra
                header = next(reader)
                fitness_col = header.index("over_time_best_fitness")
                for line in reader:
                    # this is the only data which has the overtime fitness filled
                    if line[1] != "EACrossover":
                        continue
                    if len(line) > 8:
                        # [1640, *5, -180, *7, -18, *35, -8, *4, -4, *13, -2, *18, -4, *1, -10, *13, +2, *11, -2, *15, -2, *4, +2, *7, -2, *4, +2, *14, -2, *27, -2, *21, -2, *4, +2, *5, -2, *57, -2, *42, -16, *3, -2, *152, -2, *81, -2, *80, -2, *11, -2, *55, -2, *134, -6, *5, -2, *144]
                        fitness_vals = []
                        last_fitness = None
                        for fitness in line[fitness_col][1:-1].split(", "):
                            if last_fitness is None:
                                fitness_vals.append(int(fitness))
                                last_fitness = int(fitness)
                            else:
                                if fitness.startswith("*"):
                                    fitness_vals += [last_fitness] * int(fitness[1:])
                                elif fitness.startswith("-"):
                                    last_fitness -= int(fitness[1:])
                                    fitness_vals.append(last_fitness)
                                elif fitness.startswith("+"):
                                    last_fitness += int(fitness[1:])
                                    fitness_vals.append(last_fitness)
                                else:
                                    raise "Formatting error %s" % fitness
                        fitness_vals.append(last_fitness)

                        plot(fitness_vals, line[0] + "\t" + line[1], "%s-%s.eps" % (line[0], line[1]))
                        stats[line[0]] = {**make_stats(fitness_vals), **{
                            "alphabet size": 0
                        }}
    with open(os.path.join(sys.argv[3], os.path.basename(sys.argv[1]) + ".json"), "w") as f:
        f.write(json.dumps(stats, sort_keys=True, indent=4))

    try:
        os.mkdir(os.path.join(sys.argv[3], "step_stats"))
    except FileExistsError:
        pass
    with open(os.path.join(sys.argv[3], "step_stats", os.path.basename(sys.argv[1]) + ".json"), "w") as f:
        f.write(json.dumps(step_stats, sort_keys=True, indent=4))

    try:
        os.mkdir(os.path.join(sys.argv[3], "local_minima_steps"))
    except FileExistsError:
        pass
    with open(os.path.join(sys.argv[3], "local_minima_steps", os.path.basename(sys.argv[1]) + ".json"), "w") as f:
        f.write(json.dumps(local_minima_steps_stats, sort_keys=True, indent=4))

    try:
        os.mkdir(os.path.join(sys.argv[3], "percent_change_size_stats"))
    except FileExistsError:
        pass
    with open(os.path.join(sys.argv[3], "percent_change_size_stats", os.path.basename(sys.argv[1]) + ".json"),
              "w") as f:
        f.write(json.dumps(percent_change_size_stats, sort_keys=True, indent=4))
