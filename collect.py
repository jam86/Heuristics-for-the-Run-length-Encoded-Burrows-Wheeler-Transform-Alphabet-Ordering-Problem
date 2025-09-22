#!/usr/bin/python3

import os
import sys
from multiprocessing import Pool as ThreadPool
import subprocess
import csv
import mgzip
import glob

longEATimeRun = False
longEACrossoverTimeRun = False
writeEAOverTimeData = False
EACrossoverBiasedStart = False
fullTextOnly = False
fullTextLandscape = False
outputTransforms = False
EaCrossoverWithLocalSearch = False
shorterEaTimeLimit = False
insertInLocalSearch = False
noSwapInLocalSearch = False
permute = False
permuteCollectBWT = False
longTimeLimit = False
longTimeLimitLengthHours = 68
runEaAdjacency = False
passedSeed = "8154982700330878"
seededStart = False

def _split(buf):
	line = buf.split("\0")
	return (line[0], line[1:])

def collect(inputPath):
	print(inputPath)
	passingArgs = []
	argChecks = {
		"EAFixedTime": longEATimeRun,
		"EACrossoverFixedTime": longEACrossoverTimeRun,
		"WriteEAOverTimeData": writeEAOverTimeData,
		"EACrossoverBiasedStart": EACrossoverBiasedStart,
		"FullTextOnly": fullTextOnly,
		"FullTextBWTLandscape": fullTextLandscape,
		"EAFullTextWithLocalSearch": EaCrossoverWithLocalSearch,
		"TimeLimit": shorterEaTimeLimit,
		"LocalSearchIncludeInsertion": insertInLocalSearch,
		"LocalSearchExcludeSwap": noSwapInLocalSearch,
		"permutations": permute,
		"includebwtstrings": permuteCollectBWT,
		"EAAdjacency": runEaAdjacency,
		"Seed": seededStart
	}
	for k,v in argChecks.items():
		valid = v
		if isinstance(v, list):
			valid = False
			for x in v:
				valid = valid or x
			
		if valid:
			passingArgs.append(k)
			if k == "FullTextBWTLandscape":
				passingArgs.append(sys.argv[2] + "-" + os.path.basename(inputPath) + ".dat.gz")
			elif k == "TimeLimit":
				if shorterEaTimeLimit:
					passingArgs.append("0.6")
				elif longTimeLimit:
					passingArgs.append(str(longTimeLimitLengthHours))
			elif k == "EAFullTextWithLocalSearch":
				if "SLURM_CPUS_PER_TASK" not in os.environ.keys():
					passingArgs.append("ThreadLocalSearch")
					passingArgs.append("=12")
			elif k == "Seed":
				passingArgs.append(passedSeed)
	
	process = subprocess.Popen(["java", "-jar", sys.argv[3], inputPath] + passingArgs, stdout=subprocess.PIPE)
	stdoutdata, stderrdata = process.communicate()
	print(stderrdata)
	
	methods = {}
	beginnings = [
		b"firstAppearance",
		b"FlattenedFDA",
		b"DeflateWithoutBWT",
		b"romanAlphabet",
		b"FDA",
		b"RLEWithoutBWT"
		b"FlattenedEAFromFDA",
		b"permute"
	]
	#buf = ""
	
	for line in stdoutdata.splitlines():
		if line != "":
		#for beginning in beginnings:
		#	if line.startswith(beginning) and buf != "":
		#		data = _split(buf[:-1])
		#		methods[data[0]] = data[1]
		#		buf = ""
		#buf += line.decode("utf-8") + "\n"
			#print(line, inputPath)
			try:
				data = _split(line.decode("utf-8"))
			except:
				print("Error with data: '%s'" % line.decode("utf-8"))
				continue
			if data[0] == "permute":
				if "permute" not in methods.keys():
					methods["permute"] = []
				methods[data[0]].append(data[1])
			else:
				methods[data[0]] = data[1]
	#if buf != "":
	#	data = _split(buf[:-1])
	#	methods[data[0]] = data[1]
	
	return (
		os.path.basename(inputPath),
		methods
	)

def output(values, extraValues, numCols, writer, method):
	extras = []

	print(len(values), numCols)
	if len(values) > numCols:
		for extraName in extraValues:
			found = False
			for i in range(len(values) - numCols):
				print(i, values[i + numCols], values)
				parts = values[i + numCols].split('@')
				extras.append(parts[1])
				found = True
			if not found:
				extras.append("")
	
	writer.writerow([
		result[0],
		method,
		values[0],
		values[1],
		values[2],
		values[3],
		values[4],
		values[5]
	] + extras)

if __name__ == "__main__":
	if len(sys.argv) < 4:
		print("Usage: %s [data directory] [output.csv.gz] [minimizationFDA.jar] [options, h for help]" % (sys.argv[0]))
		exit()
	
	singleFile = False
	reducedThreadCount = False
	anyFileType = False
	if len(sys.argv) == 5:
		for c in sys.argv[4]:
			if c in "hH":
				print("Options:\n\nS - single file mode\nR - Lower thread count (2)\nF - Run the EAs for a longer time\nG - Run only the crossover EA for a longer time\nW - Write extra run data\nB - Bias the crossover start\nT - Run full text BWT experiments\nL - Full text landscape analysis\nO - output the transforms\nK - EA crossover with local search\nI - Insert only in local search\nZ - Collect BWT strings\n")
				exit()
			
			if c in "sS":
				singleFile = True
			elif c in "rR":
				reducedThreadCount = True
			elif c in "fF":
				longEATimeRun = True
			elif c in "gG":
				longEACrossoverTimeRun = True
			elif c in "wW":
				writeEAOverTimeData = True
			elif c in "bB":
				EACrossoverBiasedStart = True
			elif c in "tT":
				fullTextOnly = True
			elif c in "Ll":
				fullTextLandscape = True
			elif c in "oO":
				outputTransforms = True
			elif c in "kK":
				EaCrossoverWithLocalSearch = True
			elif c in "pP":
				shorterEaTimeLimit = True
			elif c in "iI":
				insertInLocalSearch = True
				noSwapInLocalSearch = True
			elif c in "qQ":
				permute = True
				permuteCollectBWT = True
			elif c in "zZ":
				permuteCollectBWT = True
			elif c in "aA":
				anyFileType = True
			elif c in "uU":
				longTimeLimit = True
			elif c in "nN":
				runEaAdjacency = True
			elif c in "cC":
				seededStart = True
	
	files = []
	if singleFile:
		files.append(sys.argv[1])
	else:
		if anyFileType:
			files = glob.glob(os.path.join(sys.argv[1], "*"))
		else:
			for f in os.listdir(sys.argv[1]):
				if f.endswith(".txt") or f.endswith(".fna.gz"):
					files.append(os.path.join(sys.argv[1], f))
	print(files)
	
	threadCount = os.cpu_count()
	if "SLURM_CPUS_PER_TASK" in os.environ.keys():
		threadCount = os.environ["SLURM_CPUS_PER_TASK"]
	if reducedThreadCount:
		threadCount = 2
	pool = ThreadPool(threadCount)
	results = pool.map(collect, files)
	if fullTextLandscape:
		exit()
	
	extraValues = []
	numCols = 6
	for result in results:
		print(result)
		for method, values in result[1].items():
			if isinstance(values, list) and isinstance(values[0], list):
				for x in values:
					if len(x) > numCols:
						for i in range(len(x) - numCols):
							parts = x[i + numCols].split('@')
							if parts[0] not in extraValues:
								extraValues.append(parts[0])
			else:
				if len(values) > numCols:
					for i in range(len(values) - numCols):
						parts = values[i + numCols].split('@')
						if parts[0] not in extraValues:
							extraValues.append(parts[0])
	
	with open(sys.argv[2], "wb") as f:
		with mgzip.open(f, "wt", thread=threadCount) as gz:
			writer = csv.writer(gz)
			writer.writerow(["file", "method", "factor_lengths", "ordering", "fitness", "ns_time", "factor_split_vals", "original_size"] + extraValues)
			
			for result in results:
				for method, values in result[1].items():
					print(method)
					if isinstance(values, list) and isinstance(values[0], list):
						for x in values:
							output(x, extraValues, numCols, writer, method)
					else:
						output(values, extraValues, numCols, writer, method)
