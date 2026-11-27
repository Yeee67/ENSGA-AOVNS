package cc.c3q.algo.evolve.fms.bean;

import java.util.List;

public class FMSOrder
{
	public int count;
	public List<Exist> exists;
	public String product;
	public List<FMSProcess> processes;	//每个工序有先后顺序
	
	public FMSOrder() {
		super();
	}
	public FMSOrder(int count, List<Exist> exists, String product, List<FMSProcess> processes) {
		super();
		this.count = count;
		this.exists = exists;
		this.product = product;
		this.processes = processes;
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
		return "FMSOrder [count=" + count + ", exists=" + exists + ", product=" + product
				+ ", processes=" + processes + "]";
	}
	
	public static class Exist
	{
		public final int step;
		public final String name;
		public final long delay;
		public Exist(int step, String name, long delay) {
			super();
			this.step = step;
			this.name = name;
			this.delay = delay;
		}
		@Override
		public String toString() {
			return "Exist [step=" + step + ", name=" + name + ", delay=" + delay + "]";
		}
	}
}
