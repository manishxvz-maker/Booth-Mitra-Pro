package com.boothmitra.pro.warroom;

/** Local synthetic equipment/document QA issue — not individual voting data. */
public final class BoothIssueAlert {
    public enum Type { MACHINE_FAULT, AGGREGATE_CONFLICT, DUPLICATE_DOCUMENT }
    public enum Severity { LOW, MEDIUM, HIGH, CRITICAL }
    public enum Status { OPEN, ACKNOWLEDGED, ASSIGNED, RESOLVED }
    public final String id,boothId,operatorNickname,parentAdmin;
    public final int sector,revision;
    public final Type issueType;
    public final Severity severity;
    public final Status status;
    public final long updatedAt;
    public final boolean synced;
    public BoothIssueAlert(String id,String boothId,int sector,String operator,String admin,Type type,Severity severity,Status status,int revision,long updatedAt){
        if(sector<1||sector>3||id==null||!id.matches("DEMO-ISSUE-"+sector+"-[12]")||boothId==null||!boothId.matches("DEMO-"+sector+"-[12]")||
           operator==null||!operator.equals("DEMO-MAIN-"+sector)||admin==null||!admin.equals("DEMO-ADMIN-"+sector)||type==null||severity==null||status==null||revision<1||updatedAt<0)
            throw new IllegalArgumentException("Invalid synthetic issue");
        this.id=id;this.boothId=boothId;this.sector=sector;operatorNickname=operator;parentAdmin=admin;issueType=type;this.severity=severity;this.status=status;this.revision=revision;this.updatedAt=updatedAt;this.synced=false;
    }
    public static boolean transitionAllowed(Status before,Status after){
        return before==Status.OPEN&&after==Status.ACKNOWLEDGED
            ||before==Status.ACKNOWLEDGED&&(after==Status.ASSIGNED||after==Status.RESOLVED)
            ||before==Status.ASSIGNED&&after==Status.RESOLVED;
    }
}
