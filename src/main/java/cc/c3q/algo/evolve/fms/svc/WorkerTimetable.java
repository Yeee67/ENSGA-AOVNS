package cc.c3q.algo.evolve.fms.svc;

import java.util.Arrays;

import cc.c3q.algo.evolve.fms.bean.FMSWorker;

/**
 * 工人时间表：负责疲劳的累积与恢复，并实现论文 §4.2.1 的“工序前最小休息”。
 *
 * <p>疲劳递推（论文 §3.2）：
 * <pre>
 *   v = F_r · e^(-μ·q)                     休息 q 之后、开工之前的疲劳
 *   u = 1 - (1 - v) · e^(-λ·t)             加工 t 之后的疲劳
 * </pre>
 * 为保证 u ≤ FL，开工前至少需要休息（论文 Eq.(41)）
 * <pre>
 *   q_min = (1/μ) · ln( F_r / (1 - (1-FL)·e^(λ·t)) )
 * </pre>
 * 若 1 - (1-FL)·e^(λ·t) ≤ 0，则该（机器, 工人）组合不存在有限休息方案，
 * 说明“单道工序从零疲劳开始就会超过 FL”。此时按 b 方案兜底：不插入额外休息，
 * 按真实疲劳记录，并计入 {@link #fallbackAssignments} 供诊断。
 */
public class WorkerTimetable
{
	public final WorkerManager manager;
	protected final long[] timetable, starttime, worktime;
	protected final double[] fatigue;
	protected long endtime = 0;
	protected double MaxFatigue;

	public WorkerTimetable(final WorkerManager manager)
	{
		this.manager = manager;
		this.timetable = new long[manager==null ? 0 : manager.getSize()];
		this.starttime = new long[timetable.length];
		this.worktime = new long[timetable.length];
		this.fatigue = new double[timetable.length];
		this.reset();
	}

	public WorkerTimetable reset()
	{
		this.MaxFatigue = 0;
		Arrays.fill(timetable, 0);
		Arrays.fill(starttime, -1);
		Arrays.fill(worktime, 0);
		Arrays.fill(fatigue, 0);
		this.endtime = 0;
		return this;
	}

	public WorkerManager getManager()
	{
		return this.manager;
	}
	public long getEndtime()
	{
		return endtime;
	}
	public double getMaxFatigue(){ return MaxFatigue; }

	public long getWorkerWorktime(final int i_worker)
	{
		return worktime[i_worker];
	}
	public void changeWorkerWorktime(final int i_worker,long value)
	{
		worktime[i_worker]=value;
	}
	public double getWorkerFatigue(final int i_worker)
	{
		return fatigue[i_worker];
	}
	public long getWorkerWorkTime(final int i_worker){return this.worktime[i_worker];}
	public long getWorkerStarttime(final int i_worker)
	{
		long ret = starttime[i_worker];
		return ret==-1 ? 0 : ret;
	}
	public long getWorkerEndtime(final int i_worker)
	{
		return timetable[i_worker];
	}

	/**
	 * 模拟：返回该工人在 {@code starttime} 之后加工 {@code duration} 的完工时间，
	 * 计入 Eq.(41) 要求的最小休息，但不改变时间表状态。
	 */
	public long calcTime(final int i_worker, final long starttime, final long duration)
	{
		if(i_worker < 0) return duration + starttime;

		final FMSWorker worker = manager.getWorker(i_worker);
		long rest = requiredRest(worker, duration, fatigue[i_worker]);
		if(rest < 0) rest = 0;
		return Math.max(starttime, timetable[i_worker] + rest) + duration;
	}

	/**
	 * 实际：占用该工人加工一道工序，插入 Eq.(41) 的最小休息，返回完工时间。
	 */
	public long use(final int i_worker, final long starttime, long duration)
	{
		long ed;
		if(i_worker < 0){
			ed = duration + starttime;
		} else {
			final FMSWorker worker = manager.getWorker(i_worker);
			final long prevEnd = timetable[i_worker];
			final double fatigueBefore = fatigue[i_worker];		// F_r：上一道工序结束时的疲劳
			long rest = requiredRest(worker, duration, fatigueBefore);
			final boolean admissible = rest >= 0;
			if(!admissible){
				rest = 0;
				fallbackAssignments++;
			}

			final long actualStart = Math.max(starttime, prevEnd + rest);
			final long idle = Math.max(0L, actualStart - prevEnd);
			final double beforeFatigue = fatigueBefore * Math.exp(-worker.μ * idle);
			double afterFatigue = 1 - (1 - beforeFatigue) * Math.exp(-worker.fgrate * duration);
			// 可行情形下 q_min 已保证 u ≤ FL，这里只吸收浮点误差。
			if(admissible && afterFatigue > FatigueFeasibility.FL) afterFatigue = FatigueFeasibility.FL;
			if(afterFatigue < 0) afterFatigue = 0;

			fatigue[i_worker] = afterFatigue;
			if(afterFatigue > MaxFatigue) MaxFatigue = afterFatigue;
			ed = actualStart + duration;
			timetable[i_worker] = ed;
			worktime[i_worker] += duration;
			if(this.starttime[i_worker] == -1) this.starttime[i_worker] = actualStart;
		}
		if(this.endtime < ed) this.endtime = ed;

		return ed;
	}

	/**
	 * 论文 Eq.(41)：为使本道工序结束疲劳不超过 FL，工人自上一道工序结束起需要的最短休息。
	 * 返回负数表示该组合无有限休息方案（单道工序必然超限）。
	 */
	private long requiredRest(final FMSWorker worker, final long duration, final double fatigueBefore)
	{
		if(fatigueBefore <= 0) return 0;
		final double denominator = 1 - (1 - FatigueFeasibility.FL) * Math.exp(worker.fgrate * duration);
		if(!(denominator > 1e-12)) return -1;
		final double rest = Math.log(fatigueBefore / denominator) / worker.μ;
		if(!(rest > 0)) return 0;
		return (long) Math.ceil(rest);
	}

	public int getBestFiWorkerIndex(){
		int index =0; double maxFig = 0;
		for(int i=0;i<timetable.length;i++){
			if(maxFig <= fatigue [i]){index = i; maxFig = fatigue [i]; }
		}
		return index ;
	}

	/**
	 * Eq.(41) 无解的“工序-机器-工人”组合导致的兜底次数（每次解码计一次）。
	 * 仅用于诊断输出：正常实例应为 0 或极小比例。
	 */
	public static long fallbackAssignments = 0;

	public void printTime(long[] arr)
	{
		System.arraycopy(timetable, 0, arr, 0, timetable.length);
	}
	public void printTime()
	{
		for(int i=0; i<timetable.length; i++)
		{
			FMSWorker worker = manager.getWorker(i);
			System.out.println(worker + " " + timetable[i]);
		}
	}
}
