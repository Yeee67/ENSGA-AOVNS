package cc.c3q.algo.evolve.fms.svc;

import java.util.List;

import org.jgap.RandomGenerator;

import cc.c3q.algo.evolve.fms.bean.FMSOperation;
import cc.c3q.algo.evolve.fms.bean.FMSProcess;
import cc.c3q.algo.evolve.fms.bean.FMSResource;
import cc.c3q.algo.evolve.fms.bean.FMSWorker;

/**
 * 疲劳上限（论文 Eq.(41) 的存在性条件）相关的公共判定。
 *
 * <p>论文 §4.2.1 在解码前按 Eq.(41) 计算“最小休息时长”：
 * <pre>
 *   q = (1/μ) · ln( F_r / (1 - (1-FL)·e^(λ·t)) )
 * </pre>
 * 该式有有限解的前提是
 * <pre>
 *   1 - (1-FL)·e^(λ·t) &gt; 0
 * </pre>
 * 其中 t 为该工人加工该工序的工时（基础工时 / 效率），FL = 0.85。
 * 公开实例中并非所有“工序-机器-工人”组合都满足该条件，因此这里统一提供
 * 判定与“优先选可行组合、无解才兜底”的选择工具。
 */
public final class FatigueFeasibility
{
	/** 论文中的疲劳上限 FL。 */
	public static final double FL = 0.85;

	private FatigueFeasibility() {}

	/** 工人加工该工序的实际工时：t = 基础工时 / 效率（四舍五入到整数时间单位）。 */
	public static long processTime(final FMSOperation operation, final FMSWorker worker)
	{
		return Math.round(operation.time / worker.effect);
	}

	/** 该（机器, 工人）组合是否存在满足 u ≤ FL 的有限休息时长（Eq.(41) 的对数参数为正）。 */
	public static boolean isAdmissible(final FMSOperation operation, final FMSWorker worker)
	{
		return (1 - FL) * Math.exp(worker.fgrate * processTime(operation, worker)) < 1.0;
	}

	/** 从零疲劳开始加工该工序后的疲劳值，用于“无可行组合”时挑选最不差的一个。 */
	private static double fatigueFromRest(final FMSOperation operation, final FMSWorker worker)
	{
		return 1 - Math.exp(-worker.fgrate * processTime(operation, worker));
	}

	/**
	 * 在该机器的可用工人中随机取一个“可行”工人，返回其在 {@code device.workers} 中的下标
	 * （即 WAV 基因的取值）。若没有可行工人（整道工序单道即超限），则取“完工疲劳最小”的一个。
	 */
	public static int pickAdmissibleWorkerIndex(final RandomGenerator rg, final FMSResource device,
			final FMSOperation operation)
	{
		List<FMSWorker> workers = device.workers;
		if (workers.isEmpty()) return 0;

		int size = workers.size();
		int offset = rg.nextInt(size);
		for (int k = 0; k < size; k++)
		{
			int index = (offset + k) % size;
			if (isAdmissible(operation, workers.get(index))) return index;
		}
		return leastFatiguingWorkerIndex(device, operation);
	}

	/** 所有可用工人中“从零疲劳加工后疲劳最小”的下标（无可行组合时的兜底）。 */
	private static int leastFatiguingWorkerIndex(final FMSResource device, final FMSOperation operation)
	{
		int best = 0;
		double bestFatigue = Double.MAX_VALUE;
		for (int i = 0; i < device.workers.size(); i++)
		{
			double fatigue = fatigueFromRest(operation, device.workers.get(i));
			if (fatigue < bestFatigue)
			{
				bestFatigue = fatigue;
				best = i;
			}
		}
		return best;
	}

	/**
	 * 在该机器的可用工人中取“当前累计疲劳最低”的一个（论文 §4.2.5(2)），
	 * 并优先只在可行工人中挑选；若没有可行工人则退化为全体中疲劳最低者。
	 * 返回 WAV 基因的取值（{@code device.workers} 的下标）。
	 */
	public static int lowestFatigueWorkerIndex(final FMSResource device, final FMSOperation operation,
			final WorkerTimetable timetable)
	{
		List<FMSWorker> workers = device.workers;
		if (workers.isEmpty()) return 0;

		int best = -1;
		double bestFatigue = Double.MAX_VALUE;
		for (int i = 0; i < workers.size(); i++)
		{
			FMSWorker worker = workers.get(i);
			if (!isAdmissible(operation, worker)) continue;
			double fatigue = timetable.getWorkerFatigue(timetable.manager.getWorkerIndex(worker));
			if (fatigue < bestFatigue)
			{
				bestFatigue = fatigue;
				best = i;
			}
		}
		if (best >= 0) return best;

		best = 0;
		bestFatigue = Double.MAX_VALUE;
		for (int i = 0; i < workers.size(); i++)
		{
			double fatigue = timetable.getWorkerFatigue(
					timetable.manager.getWorkerIndex(workers.get(i)));
			if (fatigue < bestFatigue)
			{
				bestFatigue = fatigue;
				best = i;
			}
		}
		return best;
	}

	/**
	 * 对已有基因做“优先可行”处理：仅当某工序的工人组合不可行、且同一机器上存在可行工人时，
	 * 才把 WAV 基因换成第一个可行工人；其余情况保持不变。
	 *
	 * <p>用于初始化（样本染色体与随机初始种群），避免初始解从零疲劳就超过 FL。
	 */
	public static void preferAdmissible(final short[] genes, final FMSGeneTool geneTool)
	{
		final int processCount = genes.length / 3;
		final int[] steps = new int[geneTool.getPartCount()];

		for (int i = 0; i < processCount; i++)
		{
			final int iPart = genes[geneTool.oG(i)];
			final int step = steps[iPart]++ + geneTool.partManager.getPartStartProcess((short) iPart);
			final FMSProcess process = geneTool.getPartInfo(iPart).processes.get(step);

			final int machineIndex = genes[geneTool.mG(i)];
			if (machineIndex < 0 || machineIndex >= process.operations.size()) continue;

			final FMSOperation operation = process.operations.get(machineIndex);
			final FMSResource device = geneTool.deviceManager.getDevice(operation.i_device);
			final int workerIndex = genes[geneTool.wG(i)];
			if (workerIndex < 0 || workerIndex >= device.workers.size()) continue;
			if (isAdmissible(operation, device.workers.get(workerIndex))) continue;

			int replacement = -1;
			for (int j = 0; j < device.workers.size(); j++)
			{
				if (isAdmissible(operation, device.workers.get(j)))
				{
					replacement = j;
					break;
				}
			}
			// 该工序没有任何可行工人时，退化为“完工疲劳最小”的工人。
			if (replacement < 0) replacement = leastFatiguingWorkerIndex(device, operation);
			genes[geneTool.wG(i)] = (short) replacement;
		}
	}
}
