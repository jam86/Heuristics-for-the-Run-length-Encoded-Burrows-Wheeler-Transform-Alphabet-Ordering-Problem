#!/bin/sh

grep "Total" output-1000/alice29.txt | awk -F', ' '{sub(/ns/, "", $2); print $2}' | jq -s add/length

