from pathlib import Path
import sys
p=Path(sys.argv[1])/'src/main/java/org/touchhle/android/CosmaEngines.java'
s=p.read_text()
if '"applejuice"' not in s:
 for old,new in [('"titanium","berryhle"}','"titanium","berryhle","applejuice"}'),('"BerryHLE · BerryPVZ"}','"BerryHLE · BerryPVZ","AppleJuiceHLE"}'),('"https://github.com/BerryPVZ/BerryHLE"}','"https://github.com/BerryPVZ/BerryHLE","https://github.com/BerryPVZ/BerryHLE"}'),('return "berryhle".equals(id)?','return "applejuice".equals(id)?"touchHLE_applejuice":"berryhle".equals(id)?')]:
  if s.count(old)!=1:raise ValueError(old)
  s=s.replace(old,new)
 p.write_text(s)
