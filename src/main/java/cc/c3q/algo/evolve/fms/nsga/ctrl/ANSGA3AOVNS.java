package cc.c3q.algo.evolve.fms.nsga.ctrl;

import java.util.Arrays;
import java.util.List;

import cc.c3q.algo.evolve.fms.genesvc.FixedShortGeneImpl;
import cc.c3q.algo.evolve.fms.genesvc2.*;
import cc.c3q.algo.evolve.fms.nsga.tool.JMTool;
import org.jgap.*;
import org.jgap.event.EventManager;
import org.jgap.impl.StockRandomGenerator;

import cc.c3q.algo.evolve.fms.bean.FMSCalcResult2;
import cc.c3q.algo.evolve.fms.genesvc.FMSGABreeder;
import cc.c3q.algo.evolve.fms.genesvc2.NFixedShortGene.NFixedShortGenePool;
import cc.c3q.algo.evolve.fms.nsga.svc.NsgaBulkFitness2;
import cc.c3q.algo.evolve.fms.nsga.svc.NsgaObjective;
import cc.c3q.algo.evolve.fms.nsga.svc.NsgaTournamentSelector2;
import cc.c3q.algo.evolve.fms.nsga.tool.Util;
import cc.c3q.algo.evolve.fms.svc.FMSGeneTool;
import cc.c3q.algo.evolve.fms.svc.FatigueFeasibility;
import cc.c3q.algo.evolve.fms.svc.WorkerTimetable;

public class ANSGA3AOVNS
{
    public final FMSGeneTool geneTool;
    public final NsgaObjective objective;
    public final int dimension;		// 优化目标的数量，应与 NsgaObjective 相对应
    public ANSGA3AOVNS(FMSGeneTool geneTool, NsgaObjective objective, int dimension)
    {
        this.geneTool = geneTool;
        this.objective = objective;
        this.dimension = dimension;
    }

    public FMSCalcResult2 calculate(int populationSize, int evolveTimes)
    {
        FMSCalcResult2 ret = new FMSCalcResult2(evolveTimes);
        calculate(populationSize, evolveTimes, ret);
        return ret;
    }
    public void calculate(int populationSize, int evolveTimes, FMSCalcResult2 ret)
    {
        ret.populationSize = populationSize;
        WorkerTimetable.fallbackAssignments = 0;
        try {
            Configuration conf = initConf(populationSize);

            short[] genes = geneTool.getDefaultGenes(conf).mappingAllele();	// 组装样本基因   //获取初始样本基因
            // 初始化阶段优先选“满足疲劳上限”的工人（论文 Eq.(41) 的前提），避免样本解从零疲劳即超限。
            FatigueFeasibility.preferAdmissible(genes, geneTool);
            NFixedShortGenePool pool = new NFixedShortGenePool(genes.length, conf); //创建一个基因池
            NFixedShortGene gene = new NFixedShortGene(pool);
            gene.setAllele(genes);
            System.out.println(gene);

            IChromosome sample = new NChromosome(conf, new Gene[] {gene});	// 生成样本染色体
            conf.setSampleChromosome(sample);   //将这个样本染色体设置到 conf 中。JGAP框架会以此为模板来创建所有新的染色体。

            // 1. 【计算参考点】计算初始解(样本解)的目标值
            ret.sampleObjectives = objective.getTotalObjective(sample); //计算初始方案的目标值
            System.out.println(String.format("sample %s (used as HV reference point)", Arrays.toString(ret.sampleObjectives)));
            //System.out.println(String.format("sample %s", Arrays.toString(ret.sampleObjectives)));

            //FMSUniqueSelector uniqueSelector = new FMSUniqueSelector(conf);
            //conf.addNaturalSelector(uniqueSelector, false);				//设置选择器，在基因操作之后执行

            //锦标赛选择,从父代和子代的混合种群中选出优胜者进入下一代
            NsgaTournamentSelector2 tournamentSelector = new NsgaTournamentSelector2(conf);
            conf.addNaturalSelector(tournamentSelector, false);			//设置选择器，在基因操作之后执行

            //设置适应度值多线程计算
            NsgaBulkFitness2 bulkFitness = new NsgaBulkFitness2(populationSize, dimension, objective, geneTool.threadManager);
            conf.setBulkFitnessFunction(bulkFitness);

            //记得在算法结束时清理对象池

            CrossoverMPX crossoverMPX = new CrossoverMPX(conf,geneTool);
            CrossoverExchange crossoverExchange = new CrossoverExchange(conf, geneTool);
            MutationPointExchange mutationPointExchange = new MutationPointExchange(conf, geneTool);
            MutationSinglePoint mutationSinglePoint = new MutationSinglePoint(conf, geneTool);
            MutationQuarterRange mutationQuarterRange = new MutationQuarterRange(conf, geneTool);

            // 2. 【传递参考点】在创建 AOVNSOperator 实例时，将 sampleObjectives 作为新参数传入
            AOVNSOperator cVnsOperator = new AOVNSOperator(conf, geneTool, objective, evolveTimes, ret.sampleObjectives);

            //自适应变邻域搜索算子
            //AOVNSOperator cVnsOperator =new AOVNSOperator(conf,geneTool,objective,evolveTimes);


            crossoverMPX.operateRate = 0.6;
            crossoverExchange.operateRate = 0.6;
            mutationPointExchange.operateRate = 0.3;
            mutationSinglePoint.operateRate = 0.3;
            mutationQuarterRange.operateRate = 0.3;
            cVnsOperator.operateRate = 0.6;


            conf.addGeneticOperator(crossoverMPX);
            conf.addGeneticOperator(crossoverExchange);
            conf.addGeneticOperator(mutationPointExchange);
            conf.addGeneticOperator(mutationSinglePoint);
            conf.addGeneticOperator(mutationQuarterRange);
            conf.addGeneticOperator(cVnsOperator);

            long starttime = System.currentTimeMillis();
            Genotype population = new Genotype(conf, new Population(conf, randomChromosomesLow(conf, geneTool, 0.75)));
            conf.getBulkFitnessFunction().evaluate(population.getPopulation());
            long timeGenerate = System.currentTimeMillis() - starttime;
            System.out.println(String.format("Random Generate time: %d", timeGenerate));

            ret.timeGenerate = timeGenerate;
            List<FMSCalcResult2.DataUnit> result = ret.data;
            for(int eTimes=0; eTimes<evolveTimes; eTimes++)
            {
                // 刷新最优染色体 fittestChromosome
                population.getPopulation().setChromosomes(population.getPopulation().getChromosomes());

                long timeOffset = System.currentTimeMillis() - starttime;
                long calcCount = bulkFitness.calcCount;
                double fittest = population.getPopulation().getChromosome(0).getFitnessValue();
                double[][] paretoArray = Util.getParetoArray(population.getPopulation(), bulkFitness);
                double[] eachObjs = Util.calcEachObjective(paretoArray);
                double[] indates = calcIndicates(paretoArray,ret.sampleObjectives);
                double[] fal = new double[0];
                result.add(new FMSCalcResult2.DataUnit(timeOffset, 0 ,0 ,calcCount, eachObjs ,fal,indates,fittest));

                System.out.println(String.format("Evolve %d time %dms %d", eTimes, timeOffset, calcCount));
                System.out.println(String.format("Evolve %d eachObjs  %s", eTimes, Arrays.toString(eachObjs)));
                System.out.println();
                population.evolve();
            }
            ret.pareto = NsgaBulkFitness2.selectParetoBest(population.getPopulation().getChromosomes());
            ret.pareto = Util.uniqueObjChromosome(ret.pareto, bulkFitness);

            ret.timeConsume = System.currentTimeMillis() - starttime;
            System.out.println(String.format("the total evolve time: %d", ret.timeConsume));
            System.out.println(String.format("the evolve times: %d", evolveTimes));
            System.out.println(String.format(
                    "fatigue-limit fallbacks (Eq.(41) has no finite rest): %d decodes", WorkerTimetable.fallbackAssignments));

            crossoverExchange.poolReset();
            mutationPointExchange.poolReset();
            mutationSinglePoint.poolReset();
            mutationQuarterRange.poolReset();
            cVnsOperator.poolReset();
            bulkFitness.poolReset();
            pool.reset();	// 释放池内存，否则外部只要保留了一个 chromosome 都会内存泄漏
        } catch (InvalidConfigurationException e) {
            throw new RuntimeException(e);
        }
    }


    public static Configuration initConf(int populationSize) throws InvalidConfigurationException
    {
        Configuration.reset();
        Configuration conf = new Configuration();
        conf.setEventManager(new EventManager());					//设置事件管理器，用于订阅相应的监听事件
        //conf.setChromosomePool(new ChromosomePool());
        conf.setRandomGenerator(new StockRandomGenerator());		//设置随机数生成器
        conf.setFitnessEvaluator(new DefaultFitnessEvaluator());	//设置适应度大小评估器

        conf.setKeepPopulationSizeConstant(false);	//不禁用会导致在每轮迭代开始和中期批量计算适应度值时，移除种群前面的个体来保证种群规模不变
        conf.setPreservFittestIndividual(false);
        conf.setMinimumPopSizePercent(0);
        conf.setPopulationSize(populationSize);
        conf.setBreeder(new FMSGABreeder());		//优化 FMSBulkFitnessFunction 计算

        return conf;
    }

    public static IChromosome[] randomChromosomesLow(Configuration conf, FMSGeneTool geneTool, double offset)
    {
        int size = conf.getPopulationSize();
        RandomGenerator rg = conf.getRandomGenerator();
        MutationPointExchange mutationPointExchange = new MutationPointExchange(conf, geneTool);
        MutationSinglePoint mutationSinglePoint = new MutationSinglePoint(conf, geneTool);

        IChromosome[] ret = new IChromosome[size];
        ret[0] = (IChromosome) conf.getSampleChromosome().clone();
        int n = ret[0].getGenes().length;
        for(int k=0; k<n; k++)
        {
            mutationPointExchange.setGeneOperateIndex(k);
            mutationSinglePoint.setGeneOperateIndex(k);
            for(int i=1; i<size; i++)
            {
                int p = (int) (i * Math.pow(rg.nextDouble(), offset));
                if(p == i) p--;
                ret[i] = (IChromosome) ret[p].clone();
                mutationPointExchange.operate(ret[i]);
                mutationSinglePoint.operate(ret[i]);
            }
        }
        // 初始化阶段再做一次“优先可行”处理：仅当该工序存在可行工人时替换 WAV 基因。
        for(int i=0; i<size; i++)
        {
            short[] allele = ((FixedShortGeneImpl) ret[i].getGene(0)).mappingAllele();
            FatigueFeasibility.preferAdmissible(allele, geneTool);
        }
        return ret;
    }

    // 修改方法签名，不再需要 sampleWeight
    public static double[] calcIndicates(double[][] paretoArray,double [] sampleWeight)
    {
        if (paretoArray == null || paretoArray.length == 0 || sampleWeight == null) {
            return new double[]{0.0, 0.0};
        }
        double[][] HVArray = new double[paretoArray.length][paretoArray[0].length];
        for(int j=0; j<paretoArray.length; j++) for(int i=0; i<paretoArray[j].length; i++)
        {
            if (Math.abs(sampleWeight[i]) < 1e-9) {
                HVArray[j][i] = 0.0; // 或者其他合适的默认值
            } else {
                HVArray[j][i] = 1 - paretoArray[j][i] / sampleWeight[i];
            }
        }
        double HV = JMTool.calcHV(HVArray);

        return new double[] {HV,0};
    }

    public static double calcIGD(double[][] paretoArray, double[][] trueParetoFront) {
        double sum = 0;

        // Find the min and max for each dimension across the trueParetoFront
        double[] min = new double[trueParetoFront[0].length];
        double[] max = new double[trueParetoFront[0].length];

        // Initialize min and max
        Arrays.fill(min, Double.MAX_VALUE);
        Arrays.fill(max, Double.MIN_VALUE);

        for (double[] point : trueParetoFront) {
            for (int i = 0; i < point.length; i++) {
                min[i] = Math.min(min[i], point[i]);
                max[i] = Math.max(max[i], point[i]);
            }
        }

        // Calculate the IGD
        for (int i = 0; i < paretoArray.length; i++) {
            double minDistance = Double.MAX_VALUE;
            for (int j = 0; j < trueParetoFront.length; j++) {
                double distance = euclideanDistance(paretoArray[i], trueParetoFront[j], min, max);
                minDistance = Math.min(minDistance, distance);
            }
            sum += minDistance;
        }
        return sum / paretoArray.length;
    }
    public static double euclideanDistance(double[] point1, double[] point2, double[] min, double[] max) {
        double sum = 0;
        // Iterate through all dimensions
        for (int i = 0; i < point1.length; i++) {
            // Normalize the difference by dividing by the range (max - min)
            double normalizedDifference = (point1[i] - point2[i]) / (max[i] - min[i]);
            sum += Math.pow(normalizedDifference, 2);
        }
        return Math.sqrt(sum);
    }
}
