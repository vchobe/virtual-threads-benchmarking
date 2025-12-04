package com.example.threadcomparison;

import org.openjdk.jmh.runner.Runner;
import org.openjdk.jmh.runner.options.Options;
import org.openjdk.jmh.runner.options.OptionsBuilder;

public class Main {
    public static void main(String[] args) throws Exception {
        // Create initial thread dump
        ThreadDumpUtil.createThreadDump("initial");
        ThreadDumpUtil.printThreadStats();
        
        // Run benchmarks
        Options opt = new OptionsBuilder()
            .include(ThreadComparisonBenchmark.class.getSimpleName())
            .forks(1)
            .build();
        
        new Runner(opt).run();
        
        // Create final thread dump
        ThreadDumpUtil.printThreadStats();
        ThreadDumpUtil.createThreadDump("final");
    }
}
