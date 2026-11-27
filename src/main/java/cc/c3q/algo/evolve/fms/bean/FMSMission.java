package cc.c3q.algo.evolve.fms.bean;

import java.util.List;

public class FMSMission implements Cloneable
{
	public String name;
	public int level;					// 1普通任务，2关重任务，3加急任务
	public long expect;		//预期完成时间
	public List<FMSOrder> orders;
	
	public FMSMission() {
		super();
	}
	public FMSMission(String name, int level, long expect, List<FMSOrder> orders) {
		super();
		this.name = name;
		this.level = level;
		this.expect = expect;
		this.orders = orders;
	}
	
	//在FMSSnapshot.getNotStartedOrders方法中做了内存映射，故必须使用原始的方法
	@Override
	public final int hashCode()
	{
		return super.hashCode();
	}
	@Override
	public final boolean equals(Object obj)
	{
		return super.equals(obj);
	}
	
	@Override
	public String toString() {
		return "FMSMission [name=" + name + ", level=" + level + ", expect=" + expect + ", orders="
				+ orders + "]";
	}
}
