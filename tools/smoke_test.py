"""Наскрізна перевірка сценарію захисту на запущеному сервері (PostgreSQL).
Запуск: python3 smoke_test.py [http://localhost:8080]"""
import json, sys, datetime as dt, urllib.request, urllib.error, concurrent.futures

BASE = sys.argv[1] if len(sys.argv) > 1 else "http://localhost:8080"
D = "@polissiauniver.edu.ua"
results = []

def req(method, path, token=None, body=None, raw=False):
    data = json.dumps(body).encode() if body is not None else None
    r = urllib.request.Request(BASE + path, data=data, method=method)
    r.add_header("Content-Type", "application/json")
    if token: r.add_header("Authorization", "Bearer " + token)
    try:
        with urllib.request.urlopen(r, timeout=20) as resp:
            content = resp.read()
            return resp.status, (content if raw else (json.loads(content) if content else {}))
    except urllib.error.HTTPError as e:
        return e.code, json.loads(e.read() or b"{}")

def check(name, cond, detail=""):
    results.append((name, bool(cond)))
    print(("PASS " if cond else "FAIL ") + name + (f"  [{detail}]" if detail else ""))

def login(email):
    s, ch = req("POST", "/api/auth/email/request", body={"email": email})
    s, tok = req("POST", "/api/auth/email/verify", body={"challengeId": ch["challengeId"], "code": ch["demoCode"]})
    return tok["token"]

now = dt.datetime.now(dt.timezone.utc)
s, b = req("POST", "/api/auth/email/request", body={"email": "hacker@gmail.com"})
check("Пошта стороннього домену відхилена (400)", s == 400, b.get("message"))
s, ch = req("POST", "/api/auth/email/request", body={"email": "student1" + D})
s, b = req("POST", "/api/auth/email/verify", body={"challengeId": ch["challengeId"], "code": "000000" if ch["demoCode"] != "000000" else "111111"})
check("Невірний код відхилено (400)", s == 400, b.get("message"))
s, b = req("POST", "/api/auth/demo/DIIA_DEMO", body={"subject": "DIIA-DEMO-0001"})
s2, b2 = req("POST", "/api/auth/demo/BANKID_DEMO", body={"subject": "BANKID-DEMO-0001"})
check("Дія (демо) і BankID (демо) → один профіль", s == 200 and b["studentId"] == b2["studentId"])

admin = login("admin" + D)
s, e = req("POST", "/api/admin/elections", admin, {"title": "Вибори голови студради (тест захисту)", "description": "демо",
          "startsAt": (now + dt.timedelta(seconds=3)).isoformat(), "endsAt": (now + dt.timedelta(days=1)).isoformat()})
eid = e["id"]
c = [req("POST", f"/api/admin/elections/{eid}/candidates", admin, {"fullName": n, "program": "програма"})[1]["id"] for n in ("Кандидат 1", "Кандидат 2")]
req("POST", f"/api/admin/elections/{eid}/registry", admin, {"emails": ["student1" + D, "student2" + D, "student3" + D]})
s, _ = req("POST", f"/api/admin/elections/{eid}/open", admin)
check("Створення й оприлюднення голосування адміністратором", s == 200)
import time; time.sleep(4)

s1, s2, s3, s4 = (login(f"student{i}" + D) for i in (1, 2, 3, 4))
s, b = req("POST", f"/api/elections/{eid}/vote", s4, {"candidateId": c[0]})
check("Студент поза реєстром не голосує (403)", s == 403, b.get("message"))
s, r = req("POST", f"/api/elections/{eid}/vote", s1, {"candidateId": c[0]})
check("Подання бюлетеня, отримано квитанцію", s == 200 and "-" in r.get("receipt", ""), r.get("receipt"))
s, b = req("POST", f"/api/elections/{eid}/vote", s1, {"candidateId": c[1]})
check("Повторний голос відхилено (409)", s == 409, b.get("message"))
s, b = req("POST", f"/api/elections/{eid}/vote", s2, {"candidateId": 999999})
check("Неіснуючий кандидат відхилено (400)", s == 400, b.get("message"))

with concurrent.futures.ThreadPoolExecutor(10) as pool:
    codes = list(pool.map(lambda _: req("POST", f"/api/elections/{eid}/vote", s3, {"candidateId": c[1]})[0], range(10)))
check("10 паралельних запитів → прийнято рівно 1 голос", codes.count(200) == 1, f"200×{codes.count(200)}, 409×{codes.count(409)}")
req("POST", f"/api/elections/{eid}/vote", s2, {"candidateId": c[1]})

s, b = req("GET", f"/api/elections/{eid}/results", s1)
check("Проміжні результати до завершення недоступні (409)", s == 409, b.get("message"))
req("POST", f"/api/admin/elections/{eid}/close", admin)
req("POST", f"/api/admin/elections/{eid}/publish", admin)
s, res = req("GET", f"/api/elections/{eid}/results", s1)
votes = {x["fullName"]: x["votes"] for x in res["candidates"]}
check("Автоматичний підрахунок: 1 і 2 голоси, явка 100 %", votes == {"Кандидат 1": 1, "Кандидат 2": 2} and res["turnoutPercent"] == 100.0, str(votes))
check("Перевірка цілісності: бюлетенів = учасників", res["integrityOk"])
s, chk = req("POST", "/api/ballots/verify", s1, {"receipt": r["receipt"]})
check("Квитанція підтверджує врахування без розкриття вибору", chk["counted"] and "Кандидат" not in json.dumps(chk, ensure_ascii=False))
s, pdf = req("GET", f"/api/elections/{eid}/protocol.pdf", admin, raw=True)
open("/home/claude/sv/protocol-sample.pdf", "wb").write(pdf)
check("Протокол PDF сформовано", s == 200 and pdf[:4] == b"%PDF")
s, csv = req("GET", f"/api/elections/{eid}/protocol.csv", admin, raw=True)
check("Протокол CSV сформовано", s == 200 and "Кандидат 2" in csv.decode("utf-8-sig"))
s, b = req("POST", "/api/admin/elections", s1, {"title": "x"})
check("Студент не має доступу до адмін-API (403)", s == 403)
kom = login("komisiya" + D)
s, v = req("GET", "/api/commission/audit/verify", kom)
check("Журнал аудиту цілий (ланцюжок хешів)", v.get("intact"), f"записів: {v.get('entries')}")
s, me = req("GET", "/api/me", s1)
check("Кабінет: історія участі без змісту голосу", any(h["electionId"] == eid for h in me["history"]) and "Кандидат" not in json.dumps(me, ensure_ascii=False))

print(f"\nРезультат: {sum(ok for _, ok in results)}/{len(results)} перевірок пройдено")
json.dump([{"check": n, "passed": ok} for n, ok in results], open("/home/claude/sv/smoke_results.json", "w"), ensure_ascii=False, indent=1)
