#!/usr/bin/python3
import collections
import re
import sys
import os
import glob
import xlsxwriter
from collections import OrderedDict


def load_local_search_data_file(path):
    with open(path, "r") as f:
        ysDict = {}
        ys = []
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
            #if step > countedSteps:
            #	print("Missing %d ending steps" % (step - countedSteps))
            else:
                match = re.match("\[(.*)\]: ([\d]+)", line)
                try:
                    ordering = match.group(1)
                    prevValue = int(match.group(2))
                except:
                    print("Failed")
                    exit()
                ys.append((ordering, prevValue))
                countedSteps += 1
        if prevRun != "":
            ysDict[prevRun] = ys

        return ysDict


if __name__ == "__main__":
    if len(sys.argv) < 4:
        print("Usage: %s [local search data directory] [original data directory] [report output xlsx]" % (sys.argv[0]))
        exit()

    original_files_list = [os.path.basename(x) for x in glob.glob(os.path.join(sys.argv[2], "*")) if os.path.isfile(x)]
    expecting_start_orders = {}

    # file -> run name -> correct bool
    incorrect_start_order_data = collections.OrderedDict()
    # file -> num
    num_orderings = {}
    for dirname in glob.glob(os.path.join(sys.argv[1], "*")):
        if not os.path.isdir(dirname):
            continue
        for fname in glob.glob(os.path.join(dirname, "*")):
            if os.path.isdir(fname):
                continue
            if os.path.basename(fname) not in original_files_list:
                continue
            print(fname)
            if fname not in incorrect_start_order_data.keys():
                incorrect_start_order_data[fname] = collections.OrderedDict()
                num_orderings[fname] = 0

            data = load_local_search_data_file(fname)
            for run_start, vs in data.items():
                start_order = None
                if ": " in run_start:
                    run_name, start_order = run_start.split(": ")
                else:
                    start_order = vs[0][0]
                    run_name = run_start
                #print(run_name, start_order)
                if run_name in expecting_start_orders.keys():
                    incorrect_start_order_data[fname][run_name] = expecting_start_orders[run_name] == start_order
                else:
                    incorrect_start_order_data[fname][run_name] = True
                    expecting_start_orders[run_name] = start_order
            num_orderings[fname] = len(data)
        for fname in original_files_list:
            fname_key = os.path.join(dirname, fname)
            if fname_key not in num_orderings.keys():
                num_orderings[fname_key] = 0
                incorrect_start_order_data[fname_key] = {}

    workbook = xlsxwriter.Workbook(sys.argv[3])
    worksheet = workbook.add_worksheet()

    format_red = workbook.add_format({"bg_color": "#FF0000"})
    format_green = workbook.add_format({"bg_color": "#0000FF"})

    row = 0
    col = 0
    for fname, num in num_orderings.items():
        worksheet.write(row, col, fname)
        worksheet.write(row, col + 1, num)
        row += 1
    max_val = max(num_orderings.values())
    worksheet.conditional_format("B0:B{}".format(len(num_orderings)), {
        "type": "cell",
        "criteria": "<",
        "value": max_val,
        "format": format_red
    })
    worksheet.conditional_format("B0:B{}".format(len(num_orderings)), {
        "type": "cell",
        "criteria": "=",
        "value": max_val,
        "format": format_green
    })

    worksheet = workbook.add_worksheet()

    row = 0
    col = 0
    for fname, fdata in incorrect_start_order_data.items():
        orig_row = row
        worksheet.write(row, col, fname)
        row += 1
        for run_name, correct in fdata.items():
            worksheet.write(row, col, run_name)
            worksheet.write(row, col + 1, "Ok" if correct else "Err")
            row += 1
        row = orig_row
        col += 2

    workbook.close()
