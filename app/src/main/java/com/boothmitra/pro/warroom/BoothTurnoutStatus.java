package com.boothmitra.pro.warroom;

/** Immutable neutral aggregate snapshot. Missing totals are unknown, not zero. */
public final class BoothTurnoutStatus {
    public final String boothId;
    public final Integer totalAssigned,totalMarked,totalPending;
    public final long lastSyncedAt;
    public BoothTurnoutStatus(String boothId,Integer total,Integer marked,long snapshotAt){
        if(boothId==null||!boothId.matches("DEMO-[1-3]-[12]")||(total==null)!=(marked==null)||snapshotAt<0)
            throw new IllegalArgumentException("Invalid synthetic snapshot");
        if(total!=null&&(total<0||total>100000||marked<0||marked>total))throw new IllegalArgumentException("Invalid aggregate");
        this.boothId=boothId;totalAssigned=total;totalMarked=marked;totalPending=total==null?null:total-marked;lastSyncedAt=snapshotAt;
    }
    public Double getTurnoutPercent(){return totalAssigned==null||totalAssigned==0?null:100.0*totalMarked/totalAssigned;}
    /** No actual feed configured; never return LIVE on a timestamp alone. */
    public String computeBadge(long nowMs){
        if(lastSyncedAt<=0||lastSyncedAt>nowMs||totalAssigned==null||totalAssigned==0)return "OFFLINE / UNKNOWN";
        if(totalMarked==0)return "STALE / ZERO COUNT";
        return nowMs-lastSyncedAt>=60_000L?"STALE":"RECENT DEMO";
    }
}
