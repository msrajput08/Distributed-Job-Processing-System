#!/usr/bin/env python3
import argparse,concurrent.futures,statistics,time,json,platform
from smoke import register,submit,wait
p=argparse.ArgumentParser();p.add_argument("--jobs",type=int,default=100);p.add_argument("--clients",type=int,default=8);a=p.parse_args()
assert 1<=a.jobs<=10000 and 1<=a.clients<=64
token=register();start=time.monotonic()
with concurrent.futures.ThreadPoolExecutor(max_workers=a.clients) as pool:
    ids=list(pool.map(lambda _:submit(token),range(a.jobs)))
    completed=list(pool.map(lambda job:wait(token,job,"COMPLETED",timeout=180)["job"],ids))
elapsed=time.monotonic()-start
print(json.dumps({"jobs":len(completed),"elapsedSeconds":elapsed,"endToEndJobsPerSecond":len(completed)/elapsed,"meanHandlerMs":statistics.mean(j["durationMs"] for j in completed),"clientEnvironment":platform.platform(),"concurrentClients":a.clients},indent=2))
