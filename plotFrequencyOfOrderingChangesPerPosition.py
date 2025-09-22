#!/usr/bin/python3

import sys
import os
import gzip
import mgzip
import matplotlib.pyplot as plt
import numpy as np
import statistics
import json
from scipy import stats as scistats
import re
import math
import glob
from more_itertools import pairwise
import seaborn as sns


def ordering_from_text(ordering_text):
    return re.findall("(?:(0x..|.)(?:, )?)+?", ordering_text)


def load_local_search_data_file(path):
    if path.endswith(".gz"):
        with open(path, "rb") as f:
            with mgzip.open(f, "rt", thread=os.cpu_count()) as gz:
                return _load_local_search_data_file(gz)
    else:
        with open(path, "r") as f:
            return _load_local_search_data_file(f)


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
        #	print("Missing %d ending steps" % (step - countedSteps))
        elif line.startswith("# "):
            match = re.match("\[(.*)\]: ([\d]+)", line[2:])
            orderings.append((True, ordering_from_text(match.group(1))))
        else:
            match = re.match("\[(.*)\]: ([\d]+)", line)
            orderings.append((False, ordering_from_text(match.group(1))))
            try:
                prevValue = int(match.group(2))
            except:
                break
            ys.append(prevValue)
            countedSteps += 1
    if prevRun != "":
        ysDict[prevRun] = ys
        orderingsPerRun[prevRun] = orderings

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

    min_vals = []
    for _, vs in ysDict.items():
        min_vals.append(min(vs))
    # stats[sys.argv[1]] = make_stats(min_vals)
    # step_stats[sys.argv[1]] = make_stats(steps)
    # local_minima_steps_stats[sys.argv[1]] = make_stats(steps_to_local_minima)

    return orderingsPerRun


def diff_ordering_positions(a, b):
    diffs = []
    considered_indexes = []
    for index, (xa, xb) in enumerate(zip(a, b)):
        if index in considered_indexes:
            continue

        if xa != xb:
            other = None
            if a[index] == xa:
                other = b.index(xa)
            elif b[index] == xa:
                other = a.index(xb)

            diffs.append((index, other))

    return diffs


def remove_symmetric(xs):
    new_xs_indexes = []
    for i, (a, b) in enumerate(xs):
        if (b, a) in xs:
            j = xs.index((b, a))
            if j in new_xs_indexes:
                continue
        new_xs_indexes.append(i)

    return [x for i, x in enumerate(xs) if i in new_xs_indexes]


def calculate_insert_indexes(positions):
    prev_a = None
    prev_b = None
    move_size = None
    moved_indexes = []
    for i, (a, b) in enumerate(positions):
        if move_size is not None and prev_a is not None and (not (prev_a == a + 1 or prev_a == a - 1) or
                                                             not (prev_b == b + 1 or prev_b == b - 1)):
            if a - b != move_size:
                move_size = a - b
                moved_indexes = []
        else:
            move_size = a - b
        moved_indexes.append(i)
        prev_a = a
        prev_b = b

    insert_vals = []
    insert_begin = None
    moved_begin = None
    displaced_begin = None
    displaced_end = None
    displaced_size = None
    for i, (a, b) in enumerate(positions):
        if i not in moved_indexes:
            insert_vals.append((a, b))
            insert_begin = min(insert_begin, a) if insert_begin is not None else a
            moved_begin = min(moved_begin, b) if moved_begin is not None else b
        else:
            displaced_begin = min(displaced_begin, a) if displaced_begin is not None else a
            displaced_end = min(displaced_end, b) if displaced_end is not None else b
            displaced_size = a - b

    displaced_len = len(moved_indexes)
    moved_size = len(positions) - displaced_len
    return insert_begin, move_size, moved_begin, displaced_begin, displaced_size, displaced_end, \
           moved_size, displaced_len


def calculate_diff_type(a, b):
    positions = diff_ordering_positions(a, b)
    positions = remove_symmetric(positions)

    if len(positions) == 1:
        return "swap", positions
    else:
        from_index, move_size, to_index, displaced_begin, displaced_size, displaced_end, moved_size, displaced_len = \
            calculate_insert_indexes(positions)
        if move_size >= displaced_size > 0 and moved_size > displaced_len:
            return "insert", (
                displaced_begin,
                displaced_len,
                displaced_end
            )
        else:
            return "insert", (
                from_index,
                moved_size,
                to_index
            )


def plot(data, retain_data, labels, output):
    plt.figure(figsize=(28, 21))
    cmap = sns.cubehelix_palette(as_cmap=True, light=.9)
    # cmap.set_under(".5")
    # mask = data == np.nan
    # sns.heatmap(data)#, xticklabels=labels, cmap=cmap)#, mask=mask, vmin=round(minFitness, -2), vmax=round(maxFitness, -2))
    # plt.ylabel("Move To Index")
    plt.bar(labels, data, label="Improvements")
    plt.bar(labels, retain_data, label="Searched")
    plt.ylabel("Frequency of moves")
    plt.xlabel("Alphabet Index")
    plt.savefig(output)
    # plt.show()


if __name__ == "__main__":
    if len(sys.argv) < 3:
        print("Usage: %s [local search data file] [plot file output] [options]" % (sys.argv[0]))
        exit(1)
    
    disallowed_types = [
        ".png",
        ".eps",
        ".json"
    ]
    for disallowed_type in disallowed_types:
        if sys.argv[1].endswith(disallowed_type):
            exit(0)
    if os.path.isdir(sys.argv[1]):
        exit(0)

    orderingsPerRun = load_local_search_data_file(sys.argv[1])
    diff_indexes = []
    retain_diff_indexes = []
    max_ordering_index = -1
    for run_key, run_orderings in orderingsPerRun.items():
        prev_against_a = None
        for ordering_pairs in pairwise(run_orderings):
            data_a, data_b = ordering_pairs
            a_retain, ord_a = data_a
            b_retain, ord_b = data_b
            if not a_retain:
                prev_against_a = ord_a

            neighbour_type, data = calculate_diff_type(prev_against_a, ord_b)
            max_ordering_index = max(max_ordering_index, max(len(ord_a), len(ord_b)))
            if neighbour_type == "swap":
                if b_retain:
                    retain_diff_indexes.extend(list(data[0]))
                else:
                    diff_indexes.extend(list(data[0]))
            elif neighbour_type == "insert":
                from_index, move_size, to_index = data
                all_from_index = list(range(from_index, from_index + move_size))
                all_to_index = list(range(to_index, to_index + move_size))
                if b_retain:
                    retain_diff_indexes.extend(all_from_index, all_to_index)
                else:
                    diff_indexes.extend(all_from_index + all_to_index)

    plot_data = [0] * max_ordering_index
    for index in diff_indexes:
        plot_data[index] += 1
    retain_plot_data = [0] * max_ordering_index
    for index in retain_diff_indexes:
        retain_plot_data[index] += 1

    plot(plot_data, retain_plot_data, range(len(plot_data)), os.path.join(sys.argv[2], os.path.basename(sys.argv[1]) + ".png"))
