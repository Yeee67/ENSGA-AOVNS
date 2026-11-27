package cc.c3q.algo.evolve.fms.nsga.tool;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;

import org.jgap.IChromosome;
import org.jgap.Population;
import org.jgap.RandomGenerator;

import cc.c3q.algo.evolve.fms.genesvc.FMSUniqueSelector.ChromosomeContainer;
import cc.c3q.algo.evolve.fms.nsga.svc.NsgaBulkFitness2;
import gnu.trove.THashSet;

public class Util
{
	public static double[][] generateReferencePoints(int dimension, int divide)	//[ (x,y,,,), (x,y,,,), ...]
	{
		ArrayList<int[]> result = new ArrayList<int[]>(dimension*divide);
		int[] point = new int[dimension]; point[0] = 0;
		generateReferencePoints(result, point, divide, divide, 0);
		
		int count = 0;
		double[][] ret = new double[result.size()][dimension];
		for(int[] pt : result)
		{
			for(int k=0; k<pt.length; k++) ret[count][k] = pt[k] / (double)divide;
			count++;
		}
		result.clear();
		return ret;
	}
	protected static void generateReferencePoints(List<int[]> result, int[] point, int divide, int divideLeft, int cdimension)
	{
		if(divideLeft < 0) throw new IllegalStateException();
		if(point.length-1 == cdimension) {
			point[cdimension] = divideLeft;
			result.add(Arrays.copyOf(point, point.length));
		} else {
			point[cdimension+1] = 0;
			generateReferencePoints(result, point, divide, divideLeft-point[cdimension], cdimension+1);
			if(divideLeft != point[cdimension]) {
				point[cdimension]++;
				generateReferencePoints(result, point, divide, divideLeft, cdimension);
			}
		}
	}
	
	public static <T> double[] getIdealPoint(List<Unit<T>> units)
	{
		final int dimension = units.get(0).values.length;
		double[] point = new double[dimension];
		
		for(int k=0; k<dimension; k++) point[k] = Double.POSITIVE_INFINITY;
		for(Unit<?> unit : units)
		{
			double[] v = unit.values;
			for(int k=0; k<dimension; k++)
			{
				if(v[k] < point[k]) point[k] = v[k];
			}
		}
		return point;
	}
	public static <T> void ZeroToIdealPoint(List<Unit<T>> units, double[] idealPoint)
	{
		final int dimension = idealPoint.length;
		for(Unit<?> unit : units)
		{
			double[] v = unit.values;
			for(int k=0; k<dimension; k++) v[k] -= idealPoint[k];
		}
	}
	
	public static <T> ArrayList<Unit<T>> findExtremePoints(List<Unit<T>> units)
	{
		final int dimension = units.get(0).values.length;
		HashSet<Unit<T>> set = new HashSet<Unit<T>>(dimension*2);	//防止选中相同位置的点
		ArrayList<Unit<T>> result = new ArrayList<Unit<T>>();
		for(int k=0; k<dimension; k++)
		{
			Unit<T> minUnit = null;
			double minVal = Double.POSITIVE_INFINITY;
			for(Unit<T> unit : units)
			{
				if(set.contains(unit)) continue;
				boolean allZero = true;
				double maxDim = Double.NEGATIVE_INFINITY;
				for(int i=0; i<dimension; i++)
				{
					if(unit.values[i] != 0) allZero = false;
					if(i == k) continue;
					if(unit.values[i] > maxDim) maxDim = unit.values[i];
				}
				if(!allZero && maxDim<minVal) {minVal=maxDim; minUnit=unit;}	//去掉原点上的点
			}
			result.add(minUnit);
			set.add(minUnit);
		}
		return result;
	}
	public static <T> double[] getIntercepts(List<Unit<T>> extreme_points)
	{
		final int dimension = extreme_points.get(0).values.length;
		if(extreme_points.size() != dimension) throw new IllegalStateException();
		
		// Find the equation of the hyperPlane
		double[] b = new double[dimension];
		for(int i=0; i<dimension; i++) b[i] = 1.0d;	///？？？？这里为什么是1.0不应该是0.0？？？？
		
		int count = 0;
		double[][] A = new double[extreme_points.size()][dimension+1];
		for(Unit<T> s : extreme_points)		//A是极端点的极端值的集合的集合
		{
			for(int i=0; i<dimension; i++) A[count][i] = s.values[i];
			count++;
		}
		//for(double[] r : A) System.out.println(Arrays.toString(r));
		double[] x = guassianElimination(A, b);
		
		double[] intercepts = new double[dimension];
		for(int k=0; k<dimension; k++)	intercepts[k] = 1.0d/x[k];	// Find intercepts
		return intercepts;
	}
	protected static double[] guassianElimination(double[][] A, double[] b)
	{
		final int dimension = b.length;
		double[] x = new double[dimension];
		
		//这里实际上就是高斯消元
		int N = A.length;
		for(int i=0; i<N; i+=1) A[i][dimension] = b[i];
		//for(double[] r : A) System.out.println(Arrays.toString(r));
		for(int base=0; base<N-1; base++) for(int target=base+1; target<N; target++)
		{
		    double ratio = A[target][base] / A[base][base];
		    for(int term=0; term<A[base].length; term++) A[target][term] -= A[base][term]*ratio;
		}
		//for(double[] r : A) System.out.println(Arrays.toString(r));
		for(int i=0; i<N; i++) x[i] = 0.0d;
		for(int i=N-1; i>=0; i--)
		{
		    for(int known=i+1; known<N; known++) A[i][N] -= A[i][known]*x[known];
		    x[i] = A[i][N] / A[i][i];
		}
		return x;
	}
	
	public static <T> double[] normalizeMid(List<Unit<T>> units)
	{
		final int dimension = units.get(0).values.length;
		double[] mids = new double[dimension];
		for(Unit<T> unit : units)
		{
			for(int k=0; k<dimension; k++) mids[k] += unit.values[k];
		}
		int total = units.size();
		for(int k=0; k<dimension; k++) mids[k] /= total;
		for(Unit<T> unit : units) for(int k=0; k<dimension; k++)
		{
			if(mids[k] > 10e-9) unit.values[k] /= mids[k];
		}
		return mids;
	}
	public static <T> double[] normalizeMax(List<Unit<T>> units)
	{
		final int dimension = units.get(0).values.length;
		double[] maxes = new double[dimension];
		for(Unit<T> unit : units) for(int k=0; k<dimension; k++)
		{
			if(unit.values[k] > maxes[k]) maxes[k] = unit.values[k];
		}
		for(Unit<T> unit : units) for(int k=0; k<dimension; k++)
		{
			if(maxes[k] > 10e-9) unit.values[k] /= maxes[k];
		}
		return maxes;
	}

	public static <T> double[] normalizeZScore(List<Unit<T>> units) {
		final int dimension = units.get(0).values.length;
		double[] means = new double[dimension];
		double[] stdDevs = new double[dimension];

		// 计算均值
		for (Unit<T> unit : units) {
			for (int k = 0; k < dimension; k++) {
				means[k] += unit.values[k];
			}
		}
		for (int k = 0; k < dimension; k++) {
			means[k] /= units.size();
		}

		// 计算标准差
		for (Unit<T> unit : units) {
			for (int k = 0; k < dimension; k++) {
				stdDevs[k] += Math.pow(unit.values[k] - means[k], 2);
			}
		}
		for (int k = 0; k < dimension; k++) {
			stdDevs[k] = Math.sqrt(stdDevs[k] / units.size());
		}

		// 归一化
		for (Unit<T> unit : units) {
			for (int k = 0; k < dimension; k++) {
				if (stdDevs[k] > 10e-9) { // 避免除以 0
					unit.values[k] = (unit.values[k] - means[k]) / stdDevs[k];
				} else {
					unit.values[k] = 0; // 或者设置为其他默认值
				}
			}
		}
		return means; // 返回均值，方便后续分析
	}
	public static double minDistance(double[][] referencePoints, double[] point)
	{
		// 点到向量集的最小距离
		// Math.sqrt(|P|^2 - (P.R)^2/|R|^2)
		final double POSITIVE_ZERO = 1e-9d;
		double p2 = vdot(point, point);
		double min2 = Double.POSITIVE_INFINITY;
		for(double[] r : referencePoints)
		{
			double pr = vdot(point, r), r2 = vdot(r,r);
			if(r2 < POSITIVE_ZERO) continue;
			double val = p2 - pr*pr/r2;

			if(val < 0) {
				if(val > -POSITIVE_ZERO) {
					val = 0;
				} else {
					throw new IllegalStateException();
				}
			}
			if(val < min2) min2 = val;
		}
		return Math.sqrt(min2);
	}
	public static double vdot(double[] v1, double[] v2)
	{
		// 向量数量积
		if(v1.length != v2.length) throw new IllegalArgumentException();
		double r = 0;
		for(int i=0; i<v1.length; i++) r += v1[i]*v2[i];
		return r;
	}
	
	public static <T> void cardShuffling(RandomGenerator rg, T[] arr)
	{
		cardShuffling(rg, arr, arr.length);
	}
	public static <T> void cardShuffling(RandomGenerator rg, T[] arr, int count)
	{
		// 随机 count 个元素放在数组头部
		for(int i=0; i<count; i++)
		{
			int p = i + rg.nextInt(arr.length-i);
			T t = arr[i]; arr[i] = arr[p]; arr[p] = t;
		}
	}
	public static <T> void getPartElement(T[] arr, int count) {
		// 计算前 5% 的元素数量，向上取整
		int offset = (int) Math.ceil(arr.length * 0.02);

		// 除去前 5% 的剩余元素范围
		if (offset >= arr.length) {
			throw new IllegalArgumentException("Array is too small to exclude the top 5%");
		}

		// 验证 count 是否合理
		if (count > arr.length - offset) {
			throw new IllegalArgumentException("Count exceeds the number of available elements after excluding the top 5%");
		}

		// 逐一将剩余部分的前 count 个元素放到数组头部
		for (int i = 0; i < count; i++) {
			int targetIndex = offset + i; // 原位置
			T temp = arr[i]; // 临时保存头部元素
			arr[i] = arr[targetIndex]; // 将目标元素放到头部
			arr[targetIndex] = temp; // 原头部元素放到目标位置
		}
	}

	public static double[] calcEachObjective(double[][] paretoArray)
	{
		double[] objs = paretoArray[0].clone();	// 负数
		int[] indexes = new int[objs.length];
		for(int j=1; j<paretoArray.length; j++) for(int i=0; i<paretoArray[j].length; i++)
		{
			if(paretoArray[j][i] > objs[i]) {
				objs[i] = paretoArray[j][i];
				indexes[i] = j;
			}
		}
		//for(int i : indexes) System.out.println(Arrays.toString(paretoArray[i]));
		return objs;
	}
	public static double[][] getParetoArray(Population population, NsgaBulkFitness2 bulkFitness)
	{
		List<IChromosome> pareto = NsgaBulkFitness2.selectParetoBest(population.getChromosomes());
		List<IChromosome> uniques = uniqueObjChromosome(pareto, bulkFitness);
		pareto.clear();
		ArrayList<Unit<IChromosome>> paretoUnits = bulkFitness.getUnits(uniques);
		double[][] paretoArray = new double[paretoUnits.size()][];
		for(int j=0; j<paretoArray.length; j++)
		{
			paretoArray[j] = paretoUnits.get(j).values;
		}
		paretoUnits.clear();
		return paretoArray;
	}
	public static List<IChromosome> uniqueChromosome(List<IChromosome> chromosomes)
	{
		long time = System.currentTimeMillis();
		THashSet<ChromosomeContainer> set = new THashSet<ChromosomeContainer>(chromosomes.size());
		for(IChromosome chromosome : chromosomes) set.add(new ChromosomeContainer(chromosome));
		
		ArrayList<IChromosome> uniques = new ArrayList<IChromosome>(set.size());
		for(ChromosomeContainer container : set) uniques.add(container.chromosome);
		set.clear();
		
		time = System.currentTimeMillis() - time;
		System.out.println(String.format("Unique: %d / %d  %dms", uniques.size(), chromosomes.size(), time));
		return uniques;
	}
	public static List<IChromosome> uniqueObjChromosome(List<IChromosome> chromosomes, NsgaBulkFitness2 bulkFitness)
	{
		long time = System.currentTimeMillis();
		ArrayList<Unit<IChromosome>> paretoUnits = bulkFitness.getUnits(chromosomes);
		THashSet<Unit<IChromosome>> set = new THashSet<Unit<IChromosome>>(paretoUnits.size());
		for(Unit<IChromosome> unit : paretoUnits) set.add(unit);
		
		ArrayList<IChromosome> uniques = new ArrayList<IChromosome>(set.size());
		for(Unit<IChromosome> unit : set) uniques.add(unit.data);
		set.clear();
		
		time = System.currentTimeMillis() - time;
		System.out.println(String.format("UniqueObj: %d / %d  %dms", uniques.size(), chromosomes.size(), time));
		return uniques;
	}
}
