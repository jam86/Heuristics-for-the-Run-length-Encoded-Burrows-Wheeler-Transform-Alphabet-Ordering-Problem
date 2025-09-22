#!/usr/bin/python3

import sys
import glob
import matplotlib.pyplot as plt
import os
import re
import numpy as np
import gzip
import gc
from multiprocessing import Pool as ThreadPool
from functools import partial


noAvgPlot = False
limitPlotNumLines = False
plotFileSize = False
plot_range_instead_stdev = False

def _percentage_change_worker(filesize, x):
    return (x - filesize) / filesize * 100.0
    
def _make_percentage_change(data, filesize):
    d2 = np.array([float(x) for x in data])
    _percentage_change_worker(filesize, d2)
    return d2.tolist()

def _load_local_search_data_file(f):
    ysDict = {}
    orderingsPerRun = {}
    ys = []
    orderings = []
    prevRun = ""
    prevValue = None
    times = []
    steps = []
    steps_to_local_minima = []
    countedSteps = 0
    for line in f:
        if line.startswith("Run"):
            if prevRun != "":
                ysDict[prevRun] = ys
                orderingsPerRun[prevRun] = orderings
                orderings = []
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
        elif line.startswith("# "):
            continue
            # match = re.match("\[(.*)\]: ([\d]+)", line[2:])
            # orderings.append((True, ordering_from_text(match.group(1))))
        else:
            match = re.match("\[(.*)\]: ([\d]+)", line)
            orderings.append(match.group(1))
            try:
                prevValue = int(match.group(2))
            except:
                break
            ys.append(prevValue)
            countedSteps += 1
    if prevRun != "":
        ysDict[prevRun] = ys
        orderingsPerRun[prevRun] = orderings

    return ysDict

"""def plot(fitness_vals, title_part, save_path_part, filesize=None, plotPercentageChange=False, noAvgPlot=False, randomSamplesBestLine=None):
    plt.clf()
    fig = plt.figure(figsize=(8, 6), dpi=300)
    showKeys = False
    if isinstance(fitness_vals, dict):
        all_run_vals = {}
        max_run_len = 0
        special_run_vals = {}
        lens = {}
        numLines = 0
        maxLines = 4000
        for k, v in fitness_vals.items():
            # if limitPlotNumLines and numLines == maxLines:
            #    break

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
                    all_run_vals[k] = _make_percentage_change(v, filesize) #[(float(x) - filesize) / filesize * 100.0 for x in v]
                else:
                    all_run_vals[k] = v
                l = len(v)
                if l > max_run_len:
                    max_run_len = l
                lens[k] = l
                continue
            numLines += 1
            prevV = None
            
            for x in v:
                if prevV is not None:
                    if x > prevV:
                        raise Exception("%d > %d in %s" % (x, prevV, k))
                prevV = x
            
            if plotPercentageChange:
                v = _make_percentage_change(v, filesize) #[(float(x) - filesize) / filesize * 100.0 for x in v]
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
            plt.ylabel("Fitness", fontsize=16)
            plt.title(title_part, fontsize=16)
            #"Fitness over time\n" + 
        
        if randomSamplesBestLine is not None:
            fitness_vals_keys = list(fitness_vals.keys())
            num_vals = len(fitness_vals[fitness_vals_keys[0]])
            plt.plot(range(num_vals), [randomSamplesBestLine] * num_vals, label="Best random sample", linestyle="dotted")

        if showKeys:
            plt.legend()
        
        ax = plt.gca()
        ax.ticklabel_format(axis="x", style="plain")
        outpath = os.path.join(sys.argv[4], save_path_part)
        print(outpath)
        plt.savefig(outpath, dpi=300)
        plt.close()
    plt.close(fig)"""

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
        plt.savefig(os.path.join(sys.argv[4], save_path_part), dpi=300)
        plt.savefig(os.path.join(sys.argv[4], save_path_part + ".png"), dpi=300)
    
def _load_random_sample(path):
    fitness_random_samples = []
    with open(path, "rb") as f:
        with gzip.open(f, "rt") as gz: #, thread=os.cpu_count()) as gz:
            for line in gz:
                line = line.split('\0')
                #print(line)
                fitness_random_samples.append(int(line[0].replace(".0", "")))
    return fitness_random_samples

if __name__ == "__main__":
    if len(sys.argv) < 5:
        print("Usage: %s [data directory] [original data directory] [random sample directory] [plot base output] [options]" % (sys.argv[0]))
        exit()
    
    if len(sys.argv) > 5:
        for x in sys.argv[5:]:
            if x in "rR":
                plot_range_instead_stdev = True
                print("Plotting range instead of stdev")

    plot_data_lens = [1000, 5000]
    
    original_file_list = glob.glob(os.path.join(sys.argv[2], "*"))
    for orig_file in original_file_list:
        orig_base_name = os.path.basename(orig_file)
        fpath = os.path.join(sys.argv[1], orig_base_name)
        if not os.path.exists(fpath):
            print("Missing {} for {}".format(orig_base_name, sys.argv[1]))
            continue
        filesize = os.path.getsize(orig_file)
        
        min_random_sample = None
        random_sample_path = os.path.join(sys.argv[3], "cantrbry.csv.gz-{}.dat.gz".format(orig_base_name))
        random_sample_data = _load_random_sample(random_sample_path)
        for sample in random_sample_data:
            if min_random_sample is None or sample < min_random_sample:
                min_random_sample = sample
        if min_random_sample is not None:
            min_random_sample = (float(min_random_sample) - filesize) / filesize * 100.0
        
        with open(fpath) as f:
            ysDict = _load_local_search_data_file(f)
            
            for plot_len in plot_data_lens:
                plotData = {}
                for k, vs in ysDict.items():
                    plotData[k] = vs[:plot_len]

                plotter = Plotter()
                plotter.plot(plotData, orig_base_name, "{}-{}.eps".format(orig_base_name, plot_len), filesize=filesize, plotPercentageChange=True, randomSamplesBestLine=min_random_sample)
                #"Local search limited to {} steps for {}".format(plot_len, orig_base_name)
                gc.collect()
