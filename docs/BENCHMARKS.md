# Capacity checks

Actual output from the Java 25 unit harness, synthetic UUIDs, one minute of evenly distributed insertions at 20 logical ticks/s followed by 600 drain ticks. Expirations run before admissions. Limit 20,000. No server in this experiment.

|Attempts/min|Peak entries|Denied|Expired|
|---:|---:|---:|---:|
|100|50|0|100|
|1000|500|0|1000|
|5000|2500|0|5000|
|10000|5000|0|10000|
|50000|20000|10000|40000|

All queues ended empty. Arrival order within the tick can change these numbers on a server. At steady state estimate loaded leases from actual eligible arrivals/s times mean loaded residence in seconds. Reentries, kills and unloads change that estimate. Gold blocks/hour alone cannot determine arrivals.

## Server benchmark protocol (unrun)

Use identical clean world snapshots, server build, player positions, JVM heap, simulation distance and farm state. Compare without JAR against enabled, restarting between runs. Warm up 5 min, record 15 min at each rate above, repeat three times, then a 6 h soak at sustainable throughput and repeat with blocked collection. Measure actual portal exits and kill chamber entries using independent counters in both runs. Record drops, XP and gold blocks separately. Capture spark profiles, tick durations (mean, p95, p99), TPS, post-GC heap, GC pauses, event and tick-end cost, and sample stats every 10 s. Verify post-drain queue, loaded count and heap trend. No production TPS, MSPT, spark, memory, throughput or long-run stability results are claimed.
