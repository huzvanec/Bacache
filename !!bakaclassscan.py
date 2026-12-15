
import requests
import itertools
import string
import time
import random

charset = string.digits + string.ascii_uppercase
codes = [''.join(c) for c in itertools.product(charset, repeat=2)]

random.shuffle(codes)

url_template = "https://bakalari.ceskolipska.cz/api/3/timetable/permanent/class/{}"

api_key = ""

headers = {
    "Content-Type": "application/x-www-form-urlencoded",
    "Authorization": f"Bearer {api_key}",
    "User-Agent": "Mozilla/5.0"
}

found = []

for code in codes:
    url = url_template.format(code)
    try:
        response = requests.get(url, headers=headers, timeout=5)
        if response.status_code == 200:
            print(f"✅ Found valid classcode: {code}")
            found.append(code)
        print(f"Checked {code}")
    except requests.RequestException as e:
        print(f"⚠ Error for {code}: {e}")

    time.sleep(2)

print(found)
