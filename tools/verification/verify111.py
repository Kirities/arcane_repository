import zipfile,json,pathlib,hashlib
from PIL import Image
from io import BytesIO
jar=pathlib.Path("repo/build/libs/arcane_repository-1.1.1.jar")
with zipfile.ZipFile(jar) as z:
 assert not z.testzip()
 assert "intermediary" in z.read("arcane.accesswidener").decode()
 names=z.namelist()
 meta=json.loads(z.read("fabric.mod.json"))
 assert meta["version"]=="1.1.1"
 assert set(meta["entrypoints"])=={"main","client"}
 assert not any(k in n for n in names for k in ("StockTest","NetworkTest","WorldTest","Preview","org/junit/","net/minecraft/"))
 for n in names:
  if n.endswith(".json"):json.loads(z.read(n))
  if n.endswith(".png"):Image.open(BytesIO(z.read(n))).verify()
  if n.endswith(".class"):assert z.read(n)[6:8]==bytes([0,61])
 for k in ("Arcane","Terminal","Client","Sessions","Snapshot","Stock","Scan"):
  assert b'net/minecraft/class_' in z.read("dev/arcane/"+k+".class")
 a="assets/arcane_repository/"
 model=json.loads(z.read(a+"models/block/desk.json"))
 for el in model["elements"]:
  for face in el["faces"].values():
   tex=model["textures"][face["texture"][1:]]
   assert a+"textures/"+tex.split(":")[1]+".png" in names
 assert set(json.loads(z.read(a+"lang/zh_cn.json")))==set(json.loads(z.read(a+"lang/en_us.json")))
 assert "data/arcane_repository/recipes/desk.json" in names
 assert "data/arcane_repository/loot_tables/blocks/desk.json" in names
 print(len(model["elements"]), "elements",len(names),"entries")
 print(hashlib.sha256(jar.read_bytes()).hexdigest(),jar.name)



