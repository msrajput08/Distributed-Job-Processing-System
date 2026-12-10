#!/usr/bin/env python3
"""Real interruption of a claimed job, using a database-only CI fixture.
Run ONLY against disposable Compose services. No production handler is modified.
"""
import json, subprocess, time
from smoke import register,submit,wait,req,compose

def sql(statement):
    return subprocess.check_output(["docker","compose","exec","-T","postgres","psql","-U","jobflow","-d","jobflow","-v","ON_ERROR_STOP=1","-Atc",statement],text=True)

def redis(*args):
    return json.loads(subprocess.check_output(["docker","compose","exec","-T","redis","redis-cli","--json",*args],text=True))

def main():
    ids=subprocess.check_output(["docker","compose","ps","-q","worker"],text=True).split()
    assert len(ids)==2,"Expected two worker containers"
    token=register()
    compose("stop","worker")
    fixture="""CREATE FUNCTION ci_hold_completion() RETURNS trigger LANGUAGE plpgsql AS $$
    BEGIN
      IF OLD.status='PROCESSING' AND NEW.status='COMPLETED' THEN PERFORM pg_sleep(45); END IF;
      RETURN NEW;
    END; $$;
    CREATE TRIGGER ci_hold_completion BEFORE UPDATE ON jobs FOR EACH ROW EXECUTE FUNCTION ci_hold_completion();"""
    sql(fixture)
    try:
        subprocess.run(["docker","start",ids[0]],check=True)
        job=submit(token,maxRetries=2)
        first=wait(token,job,"PROCESSING",90)["job"]
        assert first["attempts"]==1 and first["workerId"]
        key="jobflow:jobs:normal"
        entries=redis("XRANGE",key,"-","+")
        message=next(entry[0] for entry in entries if job in entry[1])
        assert redis("XPENDING",key,"jobflow-workers",message,message,"1")
        subprocess.run(["docker","kill",ids[0]],check=True)
    finally:
        sql("DROP TRIGGER IF EXISTS ci_hold_completion ON jobs; DROP FUNCTION IF EXISTS ci_hold_completion();")
        subprocess.run(["docker","start",ids[1]],check=True)
    try:
        recovered=wait(token,job,"COMPLETED",190)
        assert recovered["job"]["attempts"]==2
        assert recovered["job"]["workerId"]!=first["workerId"]
        assert any("Worker lease expired" in e["message"] for e in recovered["history"])
        deadline=time.monotonic()+60
        while time.monotonic()<deadline:
            if not redis("XPENDING",key,"jobflow-workers",message,message,"1"):break
            time.sleep(1)
        else:raise AssertionError("Abandoned Redis entry was not acknowledged")
        compose("restart","postgres")
        deadline=time.monotonic()+60
        while time.monotonic()<deadline:
            try:
                assert req("/jobs/"+job,token=token)["job"]["status"]=="COMPLETED"
                break
            except (OSError,RuntimeError):
                time.sleep(1)
        else:raise AssertionError("Completed job not accessible after PostgreSQL restart")
        print("Crash recovery passed: killed worker with committed claim, second worker retried, abandoned pending entry reclaimed, result persisted across PostgreSQL restart")
    finally:
        compose("up","-d","--wait","--wait-timeout","120","--scale","worker=2","worker")
if __name__=="__main__":main()
