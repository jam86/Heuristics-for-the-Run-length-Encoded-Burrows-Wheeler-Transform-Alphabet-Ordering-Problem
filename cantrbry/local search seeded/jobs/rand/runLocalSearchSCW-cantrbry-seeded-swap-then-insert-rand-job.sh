#!/bin/bash --login
#SBATCH -p compute					# selected queue

#SBATCH --job-name=s-ls-swp-insrt-rand	# Job name
#SBATCH -o localsearch-swap-then-insert-rand.o.%J					# Job output file
#SBATCH -e localsearch-swap-then-insert-rand.e.%J					# Job error file

#SBATCH --ntasks=1							# number of parallel processes (tasks)
#SBATCH --nodes=1
#SBATCH --ntasks-per-node=1
#SBATCH --cpus-per-task=40

#SBATCH --time=3-00:00					# time limit in D-HH:MM
#SBATCH --mem-per-cpu=1024				#memory per process in MB

#SBATCH --mail-user=jam86@aber.ac.uk
#SBATCH --mail-type=ALL

#now run normal batch commands
module purge
module load java/11

mkdir -p local\ search/cantrbry-swap-then-insert-seed-rand
for i in data/cantrbry/*; do 
	java -jar "minimizationFDA.jar" "$i" LocalSearch ThreadLocalSearch =40 LocalSearchIterations 20 Seed "8154982700330878" LocalSearchIncludeInsertion LocalSearchRandomizeNeighbourOrder > "local search/cantrbry-swap-then-insert-seed-rand/$(basename ${i})"
done
