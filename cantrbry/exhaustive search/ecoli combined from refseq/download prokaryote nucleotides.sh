#!/bin/bash
while read p; do base=`basename "$p"`; wget "$p/$base""_genomic.fna.gz"; done <../refurls 
