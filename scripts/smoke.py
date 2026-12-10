#!/usr/bin/env python3
import os,time,json,urllib.request,urllib.error,uuid,subprocess,concurrent.futures,datetime
BASE=os.environ.get("API_URL","http://localhost:8080/api")
def req(path,method="GET",body=None,token=None,expected=200):
    headers={"Content-Type":"application/json"}
    if token: headers["Authorization"]="Bearer "+token
    request=urllib.request.Request(BASE+path,data=json.dumps(body).encode() if body is not None else None,headers=headers,method=method)
    try:
        with urllib.request.urlopen(request,timeout=15) as response:
            assert response.status==expected,(path,response.status,expected)
            return json.load(response)
    except urllib.error.HTTPError as e:
        if e.code==expected:return None
        raise RuntimeError(f"{path}: {e.code} {e.read().decode()}") from e
def register():
    return req("/auth/register","POST",{"email":f"smoke-{uuid.uuid4()}@example.com","password":"local-smoke-password"},expected=201)["token"]
def submit(token,kind="SHA256",payload=None,**extra):
    body={"type":kind,"priority":"NORMAL","payload":payload if payload is not None else {"text":"abc"},"maxRetries":1}
    body.update(extra)
    return req("/jobs","POST",body,token,202)["id"]
def wait(token,job,status,timeout=45):
    start=time.monotonic()
    while time.monotonic()-start<timeout:
        d=req("/jobs/"+job,token=token)
        if d["job"]["status"]==status:return d
        time.sleep(.5)
    raise AssertionError(f"{job} did not reach {status}: {d}")
def compose(*args):
    subprocess.run(["docker","compose",*args],check=True)
def main():
    req("/jobs",expected=401)
    token=register();other=register()
    req("/workers",token=token,expected=403)
    job=submit(token)
    done=wait(token,job,"COMPLETED")
    assert json.loads(done["job"]["result"])["sha256"]=="ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad"
    for kind,payload,key,value in [
        ("CSV_SUMMARY",{"csv":"a,b\n1,2\n3,4"},"rows",2),
        ("TEXT_ANALYSIS",{"text":"one one two"},"words",3),
        ("JSON_TRANSFORM",{"json":"{\"ok\":true}"},"valid",True),
        ("AGGREGATE",{"values":[1,2,3]},"sum",6)]:
        processed=wait(token,submit(token,kind,payload,priority="HIGH"),"COMPLETED")
        assert json.loads(processed["job"]["result"])[key]==value
    req("/jobs","POST",{"type":"SHA256","priority":"NORMAL","payload":{}},token,400)
    req("/jobs/"+job,token=other,expected=404)
    req("/jobs/"+job+"/cancel","POST",token=other,expected=404)
    bad=submit(token,"AGGREGATE",{"values":[1,"invalid"]})
    exhausted=wait(token,bad,"DEAD_LETTER")
    assert exhausted["job"]["attempts"]==2
    assert "RETRYING" in [x["status"] for x in exhausted["history"]]
    if os.environ.get("COMPOSE_TESTS")=="1":
        deadline=time.monotonic()+15
        while time.monotonic()<deadline:
            raw=subprocess.check_output(["docker","compose","exec","-T","redis","redis-cli","--raw","XRANGE","jobflow:dead-letter","-","+"],text=True)
            if bad in raw:break
            time.sleep(.5)
        else:raise AssertionError("Dead-letter notification missing")
    req("/jobs/"+bad+"/replay","POST",token=token)
    wait(token,bad,"DEAD_LETTER")
    due=(datetime.datetime.now(datetime.timezone.utc)+datetime.timedelta(seconds=12)).isoformat()
    scheduled=submit(token,scheduledAt=due)
    assert req("/jobs/"+scheduled,token=token)["job"]["status"]=="SCHEDULED"
    wait(token,scheduled,"COMPLETED")
    cancelled=submit(token,scheduledAt=(datetime.datetime.now(datetime.timezone.utc)+datetime.timedelta(minutes=2)).isoformat())
    req("/jobs/"+cancelled+"/cancel","POST",token=token)
    wait(token,cancelled,"CANCELLED")
    with concurrent.futures.ThreadPoolExecutor(max_workers=8) as executor:
        ids=list(executor.map(lambda _:submit(token),range(16)))
    for jid in ids:wait(token,jid,"COMPLETED")
    if os.environ.get("COMPOSE_TESTS")=="1":
        compose("exec","-T","redis","redis-cli","XADD","jobflow:jobs:normal","*","jobId",job)
        time.sleep(3)
        assert req("/jobs/"+job,token=token)["job"]["attempts"]==1
        compose("stop","redis")
        outage=submit(token)
        time.sleep(2)
        assert req("/jobs/"+outage,token=token)["job"]["status"]=="QUEUED"
        compose("start","redis")
        wait(token,outage,"COMPLETED",90)
        compose("stop","worker")
        queued=submit(token)
        time.sleep(2)
        assert req("/jobs/"+queued,token=token)["job"]["status"]=="QUEUED"
        compose("up","-d","--wait","--wait-timeout","120","--scale","worker=2","worker")
        wait(token,queued,"COMPLETED",90)
        if os.environ.get("ADMIN_EMAIL") and os.environ.get("ADMIN_PASSWORD"):
            admin=req("/auth/login","POST",{"email":os.environ["ADMIN_EMAIL"],"password":os.environ["ADMIN_PASSWORD"]})["token"]
            deadline=time.monotonic()+30
            while time.monotonic()<deadline:
                if len([w for w in req("/workers",token=admin) if w["active"]])>=2:break
                time.sleep(1)
            else:raise AssertionError("Two active workers not observed")
            req("/jobs/"+job,token=admin)
    matching=req("/jobs?query="+job[:8]+"&order=oldest",token=token)
    assert matching["totalElements"]==1 and matching["content"][0]["id"]==job
    assert req("/jobs?query="+job[:8],token=other)["totalElements"]==0
    history=req("/jobs/history",token=token)
    assert len(history)==14 and sum(x["completed"] for x in history)>=22
    assert sum(x["deadLetter"] for x in history)==2
    stats=req("/jobs/stats",token=token)
    assert stats["completed"]>=22 and stats["counts"]["CANCELLED"]==1
    assert stats["counts"]["DEAD_LETTER"]==1
    print("Smoke assertions passed")
if __name__=="__main__":main()
