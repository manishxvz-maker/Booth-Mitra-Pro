import com.boothmitra.pro.warroom.*;
public class TestAddon {
 public static void main(String[] args) {
  BoothTurnoutStatus missing=new BoothTurnoutStatus("DEMO-1-1",null,null,0);
  assert missing.getTurnoutPercent()==null && missing.totalPending==null;
  assert missing.computeBadge(100000L).startsWith("OFFLINE");
  BoothTurnoutStatus valid=new BoothTurnoutStatus("DEMO-1-1",100,75,1000);
  assert valid.getTurnoutPercent()==75.0 && valid.totalPending==25;
  assert valid.computeBadge(60999).equals("RECENT DEMO") && valid.computeBadge(61000).equals("STALE");
  assert valid.computeBadge(999).startsWith("OFFLINE");
  assert new BoothTurnoutStatus("DEMO-1-1",null,null,1000).computeBadge(1001).startsWith("OFFLINE");
  assert new BoothTurnoutStatus("DEMO-1-1",0,0,1000).computeBadge(1001).startsWith("OFFLINE");
  assert new BoothTurnoutStatus("DEMO-1-1",100,0,1000).computeBadge(1001).startsWith("STALE");
  try{new BoothTurnoutStatus("DEMO-1-1",10,11,1000);throw new AssertionError();}catch(IllegalArgumentException expected){}
  assert new TeamMember("DEMO-MAIN-1","MAIN_OPERATOR","DEMO-ADMIN-1",1,true,"0000001234",true).maskedContact().equals("XXXXXX1234");
  assert new TeamMember("DEMO-MAIN-1","MAIN_OPERATOR","DEMO-ADMIN-1",1,false,"0000001234",true).maskedContact().equals("not shared");
  try{new TeamMember("DEMO-MAIN-1","MAIN_OPERATOR","DEMO-ADMIN-1",1,true,"9876543210",true);throw new AssertionError();}catch(IllegalArgumentException expected){}
  assert BoothIssueAlert.transitionAllowed(BoothIssueAlert.Status.OPEN,BoothIssueAlert.Status.ACKNOWLEDGED);
  assert BoothIssueAlert.transitionAllowed(BoothIssueAlert.Status.ACKNOWLEDGED,BoothIssueAlert.Status.ASSIGNED);
  assert BoothIssueAlert.transitionAllowed(BoothIssueAlert.Status.ASSIGNED,BoothIssueAlert.Status.RESOLVED);
  assert !BoothIssueAlert.transitionAllowed(BoothIssueAlert.Status.OPEN,BoothIssueAlert.Status.RESOLVED);
  System.out.println("PASS Java immutable aggregate, safe contacts, and issue transition checks");
 }
}
