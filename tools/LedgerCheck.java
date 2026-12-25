import java.nio.file.*;
import java.util.*;
import java.util.zip.*;
import java.security.*;
class LedgerCheck {
  public static void main(String[] args) throws Exception {
    int files=0,changes=0;
    for (Path p:Files.list(Path.of(args[0])).toList()) {
      var root = new ChestFinder.Parser(new GZIPInputStream(Files.newInputStream(p)).readAllBytes()).root();
      var ledger=new HashMap<String,Integer>();
      if(root.get("Desk").type()!=11 ||root.get("Changes").list().isEmpty())throw new Exception("missing log");
      for(var row:root.get("Changes").list()){
        changes++;
        if(row.get("Pos").type()!=11||row.get("Slot").num()<0||row.get("Slot").num()>26)throw new Exception("wrong coordinates");
        for(String key:List.of("Before","Planned")) {
          var itm=row.get(key);
          if(itm.get("id").str().isEmpty()) continue;
          MessageDigest md=MessageDigest.getInstance("SHA-256");
          itm.get("tag").hash(md);
          ledger.merge(itm.get("id").str()+"#"+HexFormat.of().formatHex(md.digest()),itm.get("Count").num()*(key.equals("Before")?1:-1),Integer::sum);
        }
      }
      if(ledger.isEmpty()||ledger.values().stream().anyMatch(i->i!=0))throw new Exception("mismatch "+ledger);
      files++;
    }
    if(files<1) throw new Exception("no log");
    System.out.println("NBT LOG PASS: "+files+" records, "+changes+" changed slots");
  }
}
