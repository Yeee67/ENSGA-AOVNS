package cc.c3q.algo.evolve.fms.genesvc2;

import cc.c3q.algo.evolve.fms.nsga.tool.Util;
import com.google.gson.Gson;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;

import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Collectors; // 新增 import
import java.util.concurrent.locks.ReentrantLock;

import cc.c3q.algo.evolve.fms.assemble.svc.AbPartTimetable;
import cc.c3q.algo.evolve.fms.bean.*;
// ======================= START: 修改点 1 (新增 import)
// 我们需要 ANSGA3AOVNS 类中的静态方法 calcIndicates
import cc.c3q.algo.evolve.fms.nsga.ctrl.ANSGA3AOVNS;

import cc.c3q.algo.evolve.fms.nsga.svc.NsgaObjective;
import cc.c3q.algo.evolve.fms.svc.PartTimetable;
import org.jgap.*;

import cc.c3q.algo.evolve.fms.genesvc.FixedShortGeneImpl;
import cc.c3q.algo.evolve.fms.svc.FMSGeneTool;

import java.util.Deque;
import java.util.ArrayDeque;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import java.util.concurrent.CountDownLatch;
import java.util.stream.IntStream;

public class AOVNSOperator extends CVNSConcurrentOperator
{
    private static final ExecutorService qTableUpdateExecutor = Executors.newFixedThreadPool(10);

    protected NsgaObjective objective;
    static long count;
    private static final long serialVersionUID = 8695844747513002526L;

    private final int NUM_NEIGHBORHOODS = 5;
    private static final int VNS_STEPS = 8;

    private final transient Configuration m_configuration;
    private final int totalEvolveTimes;

    private int currentGeneration = 0; // 记录当前代

    /**
     * 用于存储最近 K 代的最佳目标值，以计算提升幅度。
     * 使用 Deque (双端队列) 可以方便地维持一个固定大小的“滑动窗口”。
     */
    private final Deque<double[]> recentBestObjectives = new ArrayDeque<>();
    private final int PERFORMANCE_WINDOW_SIZE = 30; // 窗口大小 K，例如跟踪最近30代

    /**
     * 当前用于“互不支配”情况的奖励乘数。
     * 这个值会根据近期性能动态调整。
     */
    private volatile double nonDominatedRewardMultiplier = 0.1;

    private AtomicInteger chromoCounter = new AtomicInteger(0);


    /**
     * 用于HV计算的固定参考点。
     * 通常由算法的初始解（sample solution）的目标值来设定。
     */
    private final double[] referencePoint;

    // 1. 创建静态的、唯一的 HttpClient 和 Gson 实例，以实现全局共享和连接复用
    // 这个 HttpClient 实例内部管理着一个连接池，是线程安全的，是解决问题的核心。
//    private static final HttpClient SINGLE_HTTP_CLIENT = HttpClient.newBuilder()
//            .version(HttpClient.Version.HTTP_1_1) // 使用 HTTP/1.1 保持长连接
//            .connectTimeout(Duration.ofSeconds(5)) // 设置一个合理的连接超时
//            .build();
    private static final HttpClient SINGLE_HTTP_CLIENT = HttpClient.newBuilder().build();

    // Gson 实例也是线程安全的，可以作为静态实例共享
    private static final Gson GSON = new Gson();

    // 2. Q-Learning 服务器的地址
    private final String qlServerUrl = "http://127.0.0.1:5000/ovns";

    // 3. 为网络请求添加一个全局锁。虽然 HttpClient 是线程安全的，
    // 但在高并发下，为了避免瞬间向Python服务器发送过多请求导致其过载，
    // 使用锁来串行化“决策”请求（choose_action），是一种稳健的保护措施。
    //private static final Object GLOBAL_NETWORK_LOCK = new Object();
    private static final ReentrantLock Q_SERVER_LOCK = new ReentrantLock();

    // 【注意】epsilon 现在是按“代”衰减（见 operate() 末尾），并由该代所有工作线程共享，
    // 因此必须是 volatile：保证代末（主线程）写入后，工作线程立即读到新值，
    // 同时避免 non-volatile double 可能的非原子写（读到半更新值）。
    private volatile double epsilon = 0.1;//田口实验最优
    private final double epsilonDecay = 0.99;
    private final double minEpsilon = 0.01;

    //存储每一代计算出的四分位数，用于状态定义
    //目标索引约定与 NsgaObjectiveThree.getCurrentObjective() 保持一致：
    //  objectives[0] = 最大完工时间 MT
    //  objectives[1] = 总能耗       TE
    //  objectives[2] = 最大疲劳度   MF
    private static class GenerationQuartiles {
        // [Q1, Q2, Q3]
        double[] mtQuartiles = {0.0, 0.0, 0.0}; // 来自 objectives[0] MT
        double[] teQuartiles = {0.0, 0.0, 0.0}; // 来自 objectives[1] TE(总能耗)
        double[] mfQuartiles = {0.0, 0.0, 0.0}; // 来自 objectives[2] MF(最大疲劳)
    }
    private volatile GenerationQuartiles currentGenerationQuartiles;

    // ======================= START: 修改点 2 (新增经验缓存和HV管理)
    //缓存一整代中发生的完整经验，包括即时奖励
    private static class ExperienceTuple {
        final int state;
        final int action;
        final double immediateReward;
        final int nextState;

        ExperienceTuple(int state, int action, double immediateReward, int nextState) {
            this.state = state;
            this.action = action;
            this.immediateReward = immediateReward;
            this.nextState = nextState;
        }
    }
    //线程安全的列表，用于收集当前代的所有经验
    private final List<ExperienceTuple> currentGenerationExperiences = Collections.synchronizedList(new ArrayList<>());
    // 用于存储上一代的HV值，以便计算增量
    private volatile double previousGenerationHV = -1.0;

    /**
     * AOVNS 自适应变邻域搜索算子。
     *
     * @param conf              JGAP 配置
     * @param geneTool          问题实例的基因工具
     * @param objective         目标函数
     * @param totalEvolveTimes  总进化代数（用于计算归一化进度）
     * @param referencePointForHV HV 计算的参考点（样本解目标值）
     */
    public AOVNSOperator(Configuration conf, FMSGeneTool geneTool, NsgaObjective objective, int totalEvolveTimes,double[] referencePointForHV)
    {
        super(conf, geneTool);
        this.m_configuration = conf;
        count = 0;
        this.objective = objective;
        this.totalEvolveTimes = totalEvolveTimes;
        // 初始化一个默认的Quartiles对象，防止在第一代早期出现空指针
        this.currentGenerationQuartiles = new GenerationQuartiles();

        // 将传入的参考点存储到成员变量中
        this.referencePoint = referencePointForHV;
    }

    // 将这些用于JSON序列化的辅助类放在 AOVNSOperator 内部作为静态内部类，保持代码整洁。
    private static class ActionRequest {
        final int state;
        final double epsilon;
        final int gen;
        final int individualIdx;
        final double progress;
        final double mt_rank;
        final double te_rank;
        final double mf_rank;
        final boolean logThis;
        //ActionRequest(int state, double epsilon) { this.state = state; this.epsilon = epsilon; }
        ActionRequest(int state, double epsilon, int gen, int idx, double prog,
                      double mt, double te, double mf, boolean log) {
            this.state = state;
            this.epsilon = epsilon;
            this.gen = gen;
            this.individualIdx = idx;
            this.progress = prog;
            this.mt_rank = mt;
            this.te_rank = te;
            this.mf_rank = mf;
            this.logThis = log;
        }
    }

    private static class ActionResponse { int action; }

    private static class UpdateQRequest {
        final int state;
        final int action;
        final double reward;
        final int next_state;
        UpdateQRequest(int state, int action, double reward, int nextState) {
            this.state = state;
            this.action = action;
            this.reward = reward;
            this.next_state = nextState;
        }
    }

    //检查解a是否强支配解b
    private boolean isDominating(double[] a, double[] b) {
        boolean atLeastOneIsStrictlyBetter = false;
        for (int i = 0; i < a.length; i++) {
            if (a[i] < b[i]) {
                // 如果 a 在任何一个目标上比 b 差（数值更小），则 a 不支配 b
                return false;
            }
            if (a[i] > b[i]) {
                // a 至少在一个目标上严格优于 b（数值更大）
                atLeastOneIsStrictlyBetter = true;
            }
        }
        return atLeastOneIsStrictlyBetter;
    }

    //检查解a是否弱支配解b
    private boolean isWeaklyDominating(double[] a, double[] b) {
        for (int i = 0; i < a.length; i++) {
            if (a[i] < b[i]) {
                // 如果 a 在任何一个目标上比 b 差（数值更小），则 a 不弱支配 b
                return false;
            }
        }
        return true; // 所有目标都大于等于 b
    }

    //最新的奖励函数，奖励值全非负
    private double calculateHybridReward(double[] startObjectives, double[] endObjectives) {
        // --- 定义新的奖励常量 ---
        final double REWARD_DOMINANCE = 5.0;              // 新解强支配旧解：最高奖励
        //final double REWARD_FIXED_MT_IMPROVEMENT = 2.0; // MT有改进时的固定奖励值
        final double REWARD_PUNISHMENT = 0.0;             // 所有惩罚项现在都为0

        // --- 第一部分：计算基于帕累托支配的核心奖励 ---
        double paretoReward = 0.0;

        if (isDominating(endObjectives, startObjectives)) {
            // 情况A: 新解强支配旧解，这是最好的情况
            paretoReward = REWARD_DOMINANCE;

        } else if (isDominating(startObjectives, endObjectives)) {
            // 情况B: 旧解强支配新解，这是最坏的情况 -> 惩罚为0
            paretoReward = REWARD_PUNISHMENT;

        } else if (!isWeaklyDominating(endObjectives, startObjectives) && !isWeaklyDominating(startObjectives, endObjectives)) {
            // 情况C: 互不支配，鼓励探索
            // 我们保留之前的逻辑，根据改进目标的数量给予奖励
            int improvements = 0;
            for (int i = 0; i < startObjectives.length; i++) {
                if (endObjectives[i] > startObjectives[i]) {
                    improvements++;
                }
            }
            paretoReward = 0.5 + improvements * 0.5; // 基础奖励 + 额外奖励，这个值总是正数

//            double baseTradeOffReward = 0.5 + improvements * 0.5;
//            // 3. 【关键修改】应用自适应乘数
//            // 如果陷入停滞，multiplier > 1.0，这会让互不支配的解变得更有吸引力，鼓励探索
//            // 如果进展顺利，multiplier < 1.0，抑制横向搜索，专注寻找支配解
//            paretoReward = baseTradeOffReward * this.nonDominatedRewardMultiplier;

        } else {
            // 情况D: 其他情况（弱支配或相等）
            paretoReward = 0.1;
        }
        return paretoReward;
//        return paretoReward;
    }


@Override
public void operate(final Population a_population, @SuppressWarnings("rawtypes") final List a_candidateChromosomes)
{
    long time = System.currentTimeMillis();
    int inSize = a_candidateChromosomes.size();

    // 1. 【代数累加】保持不变
    currentGeneration++;

    // 2. 【计数器重置】重置本代染色体计数器，确保每个染色体能领到 0-1999 的索引
    chromoCounter.set(0);

    // 【代际开始】清空上一代的经验缓存，准备存放本代 2000*8 条经验
    currentGenerationExperiences.clear();

    // --- 修改点 1: 判定本代是否需要全量记录 ---
    // 改为每 100 代记录一次
    boolean isLoggingGen = (currentGeneration % 100 == 0);
    if (isLoggingGen) {
        System.out.println(">>> Gen " + currentGeneration + ": Initializing FULL population logging (2000 individuals)...");
    }

    // 3. 状态定义逻辑 (计算四分位数)
    List<double[]> populationObjectives = new ArrayList<>();
    if (a_candidateChromosomes != null && !a_candidateChromosomes.isEmpty()) {
        for (Object chromoObject : a_candidateChromosomes) {
            // 注意：这里获取的是变异前的目标值，用于getState定义当前状态
            populationObjectives.add(objective.getTotalObjective((IChromosome) chromoObject));
        }
        this.currentGenerationQuartiles = calculateQuartiles(populationObjectives);
    }

    // 4. 【执行并发变异】调用父类原本的并发方法
    // 它会并发调用单染色体的 operate(IChromosome chromosome, ThreadCache cc)
    super.operate(a_population, a_candidateChromosomes);

    // ======================= 代际结束处理 (HV计算/Q表更新) =======================

    double currentHV = 0.0;
    if (!populationObjectives.isEmpty() && this.referencePoint != null) {
        // --- 修改点 2: 获取变异后最新的目标值以计算准确的 HV ---
        // VNS 之后，染色体的目标值通常会发生变化
        List<double[]> updatedObjs = new ArrayList<>();
        for (Object c : a_candidateChromosomes) {
            updatedObjs.add(objective.getTotalObjective((IChromosome) c));
        }
        double[][] paretoArray = updatedObjs.toArray(new double[0][]);

        // 计算当前代的超体积
        currentHV = ANSGA3AOVNS.calcIndicates(paretoArray, this.referencePoint)[0];
    }

    // 计算延迟奖励：如果 HV 提升，则奖励 5.0
    double delayedReward = (previousGenerationHV >= 0 && (currentHV - previousGenerationHV) > 1e-9) ? 5.0 : 0.0;

    // --- 修改点 3: 批量更新 ---
    // 这里会将本代产生的所有经验（如果是第100代，则包含16000条带日志的数据）批量发给 Python
    batchUpdateQTableWithDelayedReward(delayedReward);

    // 更新上一代 HV 记录
    this.previousGenerationHV = currentHV;

    System.out.println(String.format("Gen %d finished in %dms. HV: %.4f, DelayedReward: %.1f",
            currentGeneration, System.currentTimeMillis()-time, currentHV, delayedReward));

    // ======================= 探索率衰减（每代一次） =======================
    decayEpsilon();
}

/**
 * 【探索率衰减】每个进化代调用且仅调用一次（在 operate() 末尾），
 * 本代所有个体在 VNS 决策时共享同一个 epsilon。
 * 0.99/代 + 下限 0.01：ε 由 0.1 降至 0.01 约需 230 代（1000 代时的前 23%），
 * 之后保持 0.01 的固定探索率，避免“第一代内探索就消失”。
 */
private void decayEpsilon() {
    if (this.epsilon > this.minEpsilon) {
        this.epsilon = Math.max(this.minEpsilon, this.epsilon * this.epsilonDecay);
    }
}





// ======================= START: 修改点 5 (新增批量更新方法)
private void batchUpdateQTableWithDelayedReward(double delayedReward) {
    if (currentGenerationExperiences.isEmpty()) {
        return;
    }
    System.out.println("Batch updating Q-Table with " + currentGenerationExperiences.size() + " experiences using delayed reward...");

    try {
        // 步骤 1: 创建数据列表 (这部分逻辑和之前一样)
        List<UpdateQRequest> batchRequestPayload = new ArrayList<>();
        for (ExperienceTuple experience : currentGenerationExperiences) {
            double totalReward = experience.immediateReward + delayedReward;
            batchRequestPayload.add(new UpdateQRequest(
                    experience.state,
                    experience.action,
                    totalReward,
                    experience.nextState
            ));
        }

        // 步骤 2: 将列表转换为JSON (这部分逻辑和之前一样)
        String jsonBody = GSON.toJson(batchRequestPayload);

        // 步骤 3: 构建HTTP请求 (这部分逻辑和之前一样)
        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(this.qlServerUrl + "/batch_update_q_table"))
                .header("Content-Type", "application/json")
                .timeout(Duration.ofSeconds(60))
                .POST(HttpRequest.BodyPublishers.ofString(jsonBody))
                .build();

        // 步骤 4: 【核心修改】使用同步的 send 方法，而不是异步的 sendAsync
        // 程序会在这里暂停，直到收到服务器的响应或超时
        System.out.println("Sending batch update to Q-server and waiting for response...");
        long startTime = System.currentTimeMillis();

        HttpResponse<String> response = SINGLE_HTTP_CLIENT.send(request, HttpResponse.BodyHandlers.ofString());

        long duration = System.currentTimeMillis() - startTime;
        System.out.println("...Response received from Q-server in " + duration + "ms. Status code: " + response.statusCode());

        // 步骤 5: 检查响应结果
        if (response.statusCode() != 200) {
            System.err.println("!!! BATCH Q-TABLE UPDATE FAILED !!!");
            System.err.println("    Status Code: " + response.statusCode());
            System.err.println("    Response Body: " + response.body());
        }

    } catch (java.io.IOException | InterruptedException e) {
        // send() 方法会抛出 IOException 和 InterruptedException，我们需要捕获它们
        System.err.println("!!! FAILED TO SEND/RECEIVE SYNC BATCH UPDATE !!!");
        if (e instanceof InterruptedException) {
            // 如果线程被中断，最好恢复中断状态
            Thread.currentThread().interrupt();
        }
        e.printStackTrace();
    }
}



    private GenerationQuartiles calculateQuartiles(List<double[]> objectivesList){
        GenerationQuartiles quartiles = new GenerationQuartiles();
        if (objectivesList == null || objectivesList.isEmpty()) {
            return quartiles;
        }
        int numObjectives = objectivesList.get(0).length;
        for (int i = 0; i < numObjectives; i++) {
            final int objectiveIndex = i;
            List<Double> values = objectivesList.stream()
                    .map(obj -> obj[objectiveIndex])
                    .sorted() // 排序是计算四分位数的第一步
                    .collect(Collectors.toList());

            int n = values.size();
            // 采用简单的百分位方法，对于小种群也适用
            double q1 = values.get(n / 4);
            double q2 = values.get(n / 2);
            double q3 = values.get(3 * n / 4);

            if (objectiveIndex == 0) { // MT
                quartiles.mtQuartiles = new double[]{q1, q2, q3};
            } else if (objectiveIndex == 1) { // TE(总能耗)
                quartiles.teQuartiles = new double[]{q1, q2, q3};
            } else if (objectiveIndex == 2) { // MF(最大疲劳)
                quartiles.mfQuartiles = new double[]{q1, q2, q3};
            }
        }
        return quartiles;
    }

        //QLearning
    /**
     * 【状态定义唯一真源】把一次评估得到的三维目标值转换为状态等级 [S_mt, S_te, S_mf]。
     *
     * 目标索引约定（与 NsgaObjectiveThree.getCurrentObjective() 一致）：
     *   objectives[0] = 最大完工时间 MT
     *   objectives[1] = 总能耗       TE
     *   objectives[2] = 最大疲劳度   MF
     *
     * 目标值为负数且“越大越好”，故分位数按升序存储（Q1 < Q2 < Q3，越大的值越优）：
     *   等级 0 = 优于 Q3（最优 25%），等级 1 = Q2~Q3，等级 2 = Q1~Q2，等级 3 = 差于 Q1（最差 25%）。
     *
     * 注意：getState() 与 VNS() 都必须通过本方法获取等级，禁止在别处重复实现，
     *      否则会出现 currentState 与 nextState 落在两套不同定义上的问题。
     */
    private int[] getStateRanks(double[] objectives) {
        if (this.currentGenerationQuartiles == null) {
            return new int[]{0, 0, 0}; // 安全保护：默认最好等级
        }
        int s_mt = getRank(objectives[0], this.currentGenerationQuartiles.mtQuartiles);
        int s_te = getRank(objectives[1], this.currentGenerationQuartiles.teQuartiles);
        int s_mf = getRank(objectives[2], this.currentGenerationQuartiles.mfQuartiles);
        return new int[]{s_mt, s_te, s_mf};
    }

    /**
     * 将三维状态 [S_mt, S_te, S_mf] 扁平化为一维整数ID (0..63)。
     * 权重分别为 4^2=16, 4^1=4, 4^0=1。
     */
    private int getState(double[] objectives) {
        int[] ranks = getStateRanks(objectives);
        return ranks[0] * 16 + ranks[1] * 4 + ranks[2];
    }



    @Override
    public void operate(IChromosome chromosome, ThreadCache cc)
    {
        // 1. 【索引获取】保持不变
        // 每个染色体进入此方法时领一个号牌 (0 到 1999)，用于在 CSV 中标识个体 ID
        int index = chromoCounter.getAndIncrement();
        boolean logThis = (currentGeneration % 100 == 0);
        // 2. 【进度计算】保持不变
        double progress = (double) currentGeneration / totalEvolveTimes;
        // 获取基因映射
        FixedShortGeneImpl gene = (FixedShortGeneImpl) chromosome.getGene(geneOperateIndex);
        short[] g = gene.mappingAllele();
        // 计算关键路径（用于 VNS 算子决策参考）
        List<Integer> criPath = criticalPath(g);
        VNS(chromosome, criPath, cc, index, progress, logThis);
        // 重置适应度，确保在进化框架中重新评估解的质量
        chromosome.setFitnessValueDirectly(FitnessFunction.NO_FITNESS_VALUE);
    }

    public List<Integer> criticalPath(final short[] g) {
        int geneLength = g.length / 3;
        FMSGeneTool ge = this.geneTool;
        int numJobs = ge.getPartCount();

        List<Integer> criticalPath = new ArrayList<>();


        long[] earliestStartTimes = new long[geneLength];
        long[] latestFinishTimes = new long[geneLength];
        long[] totalFloats = new long[geneLength];


        int[] stepP = new int[numJobs];


        long[] machineAvailableTime = new long[ge.deviceManager.getSize()];
        long[] workerAvailableTime = new long[ge.workerManager.getSize()];


        for (int i = 0; i < geneLength; i++) {
            // 获取当前工序信息
            int partIndex = g[ge.oG(i)];
            int operationIndex = g[ge.mG(i)];
            int workerIndex = g[ge.wG(i)];
            FMSOrder currentPart = ge.getPartInfo(partIndex);
            FMSProcess currentProcess = currentPart.processes.get(stepP[partIndex]);
            FMSOperation currentOperation = currentProcess.operations.get(operationIndex);

            earliestStartTimes[i] = Math.max(machineAvailableTime[g[ge.mG(i)]], workerAvailableTime[g[ge.wG(i)]]);

            if (stepP[partIndex] == 0) { // 只考虑工件的第一道工序
                for (FMSOrder preJob : currentProcess.preJob) {
                    for (int j = 0; j < ge.partManager.getPartCount(); j++) {
                        if (ge.partManager.getPartInfo(j) == preJob) {
                            int prePartIndex = j;
                            int preOperationIndex = findLastOperationIndex(g, prePartIndex, i);
                            if (preOperationIndex != -1) {
                                // 更新最早开始时间
                                earliestStartTimes[i] = Math.max(earliestStartTimes[i],
                                        earliestStartTimes[preOperationIndex] + ge.getPartInfo(prePartIndex)
                                                .processes.get(stepP[prePartIndex] - 1).operations.get(g[ge.mG(preOperationIndex)]).time);
                            }
                            break;
                        }
                    }
                }
            } else {
                earliestStartTimes[i] = Math.max(earliestStartTimes[i], latestFinishTimes[i - 1]);
            }

            latestFinishTimes[i] = earliestStartTimes[i] + currentOperation.time;
            machineAvailableTime[g[ge.mG(i)]] = latestFinishTimes[i];
            workerAvailableTime[g[ge.wG(i)]] = latestFinishTimes[i];
            stepP[partIndex]++;
        }
        // 计算最晚完成时间
        long projectEndTime = latestFinishTimes[geneLength - 1]; // 项目完成时间
        for (int i = geneLength - 1; i >= 0; i--) {

            int partIndex = g[ge.oG(i)];
            int operationIndex = g[ge.mG(i)];
            int workerIndex = g[ge.wG(i)];
            FMSOrder currentPart = ge.getPartInfo(partIndex);
            FMSProcess currentProcess = currentPart.processes.get(stepP[partIndex]-1);
            FMSOperation currentOperation = currentProcess.operations.get(operationIndex);

            latestFinishTimes[i] = projectEndTime;

            if (i < geneLength - 1 && g[ge.oG(i)] == g[ge.oG(i + 1)]) {
                latestFinishTimes[i] = Math.min(latestFinishTimes[i], earliestStartTimes[i + 1]);
            }
            stepP[partIndex]--;
        }

        for (int i = 0; i < geneLength; i++) {
            totalFloats[i] = latestFinishTimes[i] - earliestStartTimes[i] - ge.getPartInfo(g[ge.oG(i)])
                    .processes.get(stepP[g[ge.oG(i)]]).operations.get(g[ge.mG(i)]).time;

            if (Math.abs(totalFloats[i]) < 1e-6) {
                criticalPath.add(i);
            }
            stepP[g[ge.oG(i)]]++;
        }


        return criticalPath;
    }
    private int findLastOperationIndex(short[] g, int partIndex, int currentIndex) {
        for (int k = currentIndex - 1; k >= 0; k--) {
            if (g[this.geneTool.oG(k)] == partIndex) {
                return k;
            }
        }
        return -1;
    }


// --- 修改点 1: 方法签名增加了 individualIdx, progress, logThis 三个参数 ---
public void VNS(IChromosome chromosome, List<Integer> criticalPath, ThreadCache cc,
                int individualIdx, double progress, boolean logThis) {
    FMSGeneTool gt = this.geneTool;

    for (int step = 0; step < VNS_STEPS; step++) {
        FixedShortGeneImpl startGene = (FixedShortGeneImpl) chromosome.getGene(geneOperateIndex);
        short[] startAllele = startGene.mappingAllele();
        double[] startObjectives = objective.getTotalObjective(startAllele, 0, cc.ptb);

        // --- 与 getState() 同源计算三维等级 [S_mt, S_te, S_mf] ---
        // 必须复用 getStateRanks()，禁止在此处按目标索引重新实现一遍，
        // 否则 currentState 会与 nextState（由 getState 得到）落在两套不同的状态定义上。
        int[] ranks = getStateRanks(startObjectives);
        int r_mt = ranks[0], r_te = ranks[1], r_mf = ranks[2];

        // 状态 ID 扁平化规则与 getState() 完全一致：S_mt*16 + S_te*4 + S_mf
        int currentState = r_mt * 16 + r_te * 4 + r_mf;

        int selectedNeighborhoodIndex = 0;

        Q_SERVER_LOCK.lock();
        try {
            // --- 修改点 3: 构造扩展后的 ActionRequest，包含表格所需的所有元数据 ---
            // 将 Rank 除以 3.0 得到表格中的 0, 0.33, 0.67, 1.0 格式
            ActionRequest actionRequestPayload = new ActionRequest(
                    currentState,
                    this.epsilon,
                    this.currentGeneration, // 当前代数
                    individualIdx,           // 染色体索引
                    progress,                // 进化进度
                    r_mt / 3.0,
                    r_te / 3.0,
                    r_mf / 3.0,
                    logThis                  // 告诉Python是否需要记录日志
            );

            String jsonBody = GSON.toJson(actionRequestPayload);

            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(this.qlServerUrl + "/choose_action"))
                    .header("Content-Type", "application/json")
                    .timeout(Duration.ofSeconds(60))
                    .POST(HttpRequest.BodyPublishers.ofString(jsonBody))
                    .build();

            HttpResponse<String> response = SINGLE_HTTP_CLIENT.send(request, HttpResponse.BodyHandlers.ofString());

            if (response.statusCode() == 200) {
                ActionResponse actionResponse = GSON.fromJson(response.body(), ActionResponse.class);
                selectedNeighborhoodIndex = actionResponse.action;
            } else {
                System.err.println("Error from Q-Learning server (choose_action): " + response.statusCode());
            }

        } catch (Exception e) {
            System.err.println("!!! FAILED TO CONNECT TO Q-LEARNING SERVER (choose_action) !!!");
            e.printStackTrace();
        } finally {
            Q_SERVER_LOCK.unlock();
        }

        // --- 算子选择逻辑 (保持不变) ---
        switch (selectedNeighborhoodIndex) {
            case 0:
                if (criticalPath != null && criticalPath.size() >= 2) vns_Swap(chromosome, criticalPath, gt, cc);
                break;
            case 1:
                vns_Replace(chromosome, gt, cc);
                break;
            case 2:
                vns_Change(chromosome, gt, cc);
                break;
            default:
                System.err.println("QLearning Agent returned an invalid action: " + selectedNeighborhoodIndex);
                break;
        }

        FixedShortGeneImpl endGene = (FixedShortGeneImpl) chromosome.getGene(geneOperateIndex);
        short[] endAllele = endGene.mappingAllele();
        double[] endObjectives = objective.getTotalObjective(endAllele, 0, cc.ptb);
        int nextState = getState(endObjectives);

        // 1. 计算【即时奖励】
        double immediateReward = calculateHybridReward(startObjectives, endObjectives);

        // 2. 存入经验缓存
        currentGenerationExperiences.add(new ExperienceTuple(currentState, selectedNeighborhoodIndex, immediateReward, nextState));
    }

    // 【注意】此处不再衰减 epsilon。
    // 原实现把衰减写在本方法末尾，而本方法“每个个体”调用一次（每代约 popSize*operateRate 次），
    // 导致 0.99^(1200) ≈ 5.9e-6 的单代衰减，第 1 代内就触底 minEpsilon，探索彻底失效。
    // 现在改为在 operate() 代末统一衰减一次，同一代内所有个体共享同一个 epsilon。
}

    // --- Rank 计算辅助方法：分位数 → 等级 0..3 的唯一判定规则，仅供 getStateRanks() 调用 ---
    private int getRank(double val, double[] q) {
        if (val <= q[0]) return 3; // 差：低于25%分位
        if (val <= q[1]) return 2; // 中下：25%~50%
        if (val <= q[2]) return 1; // 中上：50%~75%
        return 0;                  // 优：高于75%分位
    }




    public void vns_Swap(IChromosome chromosome, List<Integer> criticalPath, FMSGeneTool gt,ThreadCache cc){
        //在 OSC 中随机选择两个不同值的基因进行交换，然后重新分配机器和工人，以保证新的解决方案是可行的  以最大完成时间为导向

        short []g = getGene(chromosome);

        double [] startObj = objective.getTotalObjective(g,0,cc.ptb);
        if(criticalPath.size()<2) return;

        RandomGenerator rg = this.m_configuration.getRandomGenerator();
        short [] gBefore = Arrays.copyOf(g,g.length);
        short t1 = 0, t2 = 0,t3=0;
        int s1 = 0, s2 = 0,p = 0 ; boolean flag =false;

        int maxIterations = 30000; // 设置最大循环次数
        int iterationCount = 0;  // 当前循环次数

        while (g[gt.oG(s1)] == g[gt.oG(s2)] ||  flag == false) {
            s1 = criticalPath.get(rg.nextInt(criticalPath.size()));
            s2 = criticalPath.get(rg.nextInt(criticalPath.size()));

            short [] g1 = Arrays.copyOf(g,g.length);
            t1 = g1[gt.oG(s1)]; t2 = g1[gt.oG(s2)]; g1[gt.oG(s1)] = t2; g1[gt.oG(s2)] = t1;
            flag = ((AbPartTimetable)geneTool.pTimetable).checkPrejob(g1);
            iterationCount++;
            if (iterationCount >= maxIterations) {
                // 超过最大循环次数，退出循环
                break;
            }
        }

         //检查是否找到了符合条件的 s1 和 s2
        if (iterationCount >= maxIterations) {
            // 没有找到符合条件的 s1 和 s2，不进行操作
            return; // 或者抛出异常
        }

        t1 = g[gt.oG(s1)]; t2 = g[gt.oG(s2)]; g[gt.oG(s1)] = t2; g[gt.oG(s2)] = t1;
        t1 = g[gt.mG(s1)]; t2 = g[gt.mG(s2)]; g[gt.mG(s1)] = t2; g[gt.mG(s2)] = t1;
        t1 = g[gt.wG(s1)]; t2 = g[gt.wG(s2)]; g[gt.wG(s1)] = t2; g[gt.wG(s2)] = t1;

        if(s1 < s2) {
            p = s2; t3 = g[gt.wG(s2)]; t2 = g[gt.mG(s2)]; t1 = g[gt.oG(s2)];
            for(int i=s2-1; i>s1; i--) if(g[gt.oG(i)] == t1) {g[gt.mG(p)] = g[gt.mG(i)]; g[gt.wG(p)] = g[gt.wG(i)]; p = i;}
            g[gt.mG(p)] = t2; g[gt.wG(p)] = t3;
            p = s1; t3 = g[gt.wG(s1)]; t2 = g[gt.mG(s1)]; t1 = g[gt.oG(s1)];
            for(int i=s1+1; i<s2; i++) if(g[gt.oG(i)] == t1) {g[gt.mG(p)] = g[gt.mG(i)]; g[gt.wG(p)] = g[gt.wG(i)]; p = i;}
            g[gt.mG(p)] = t2; g[gt.wG(p)] = t3;
        } else {
            p = s2; t3 = g[gt.wG(s2)]; t2 = g[gt.mG(s2)]; t1 = g[gt.oG(s2)];
            for(int i=s2+1; i<s1; i++) if(g[gt.oG(i)] == t1) {g[gt.mG(p)] = g[gt.mG(i)]; g[gt.wG(p)] = g[gt.wG(i)]; p = i;}
            g[gt.mG(p)] = t2; g[gt.wG(p)] = t3;
            p = s1; t3 = g[gt.wG(s1)]; t2 = g[gt.mG(s1)]; t1 = g[gt.oG(s1)];
            for(int i=s1-1; i>s2; i--) if(g[gt.oG(i)] == t1) {g[gt.mG(p)] = g[gt.mG(i)]; g[gt.wG(p)] = g[gt.wG(i)]; p = i;}
            g[gt.mG(p)] = t2; g[gt.wG(p)] = t3;
        }

        double [] obj = objective.getTotalObjective(g,0,cc.ptb);

        // 基于负数目标值的判断（越大越好），如果新解没有变得更好，就撤销操作。
        if (obj[0] <= startObj[0]) {
            // 新的目标值没有严格变好（更大），所以撤销这次交换
            System.arraycopy(gBefore, 0, g, 0, gBefore.length);
            // 此处不再有 return 语句
        } else {
            // 新的目标值严格变好了，接受这个新解
            count++;
            // 此处也不再有 return 语句
        }
    }



    public void vns_Replace(IChromosome chromosome,  FMSGeneTool gt,ThreadCache cc){
        //在OS中随机选择一个基因，然后从操作的备选机器集中选择一台基本处理时间最短的新机器，最后从备选工人集中为新机器选择一名当前疲劳最低的工人
        //以工人总负载最小化为导向
        short []g = getGene(chromosome);
        short [] gBefore = Arrays.copyOf(g,g.length);
        RandomGenerator rg = this.m_configuration.getRandomGenerator();
        double [] startObj = objective.getTotalObjective(g,0,cc.ptb);
        int p = rg.nextInt(g.length/3), step = 0;
        short part_id = g[gt.oG(p)];
        for(int i=0; i<p; i++) if(part_id == g[gt.oG(i)]) step++;
        step += gt.partManager.getPartStartProcess(part_id);

        List<FMSOperation> avaMachine = gt.getPartInfo(part_id).processes.get(step).operations;
        long minProcessT=10000; int tag=0;
        for(int i=0;i<avaMachine.size();i++){
            if(avaMachine.get(i).time < minProcessT){
                tag = i;
                minProcessT = avaMachine.get(i).time;
            }
        }
        g[gt.mG(p)] = (short)tag;
        FMSResource dev = geneTool.deviceManager.getDevice(avaMachine.get(g[gt.mG(p)]).i_device);
        double minFa = 100000; int min_worker = 0;
        for(FMSWorker worker:dev.workers){
            int i_worker = cc.ptb.dTimetable.getWorkerTimetable().manager.getWorkerIndex(worker);
            if (minFa < worker.fgrate) {minFa = worker.fgrate; min_worker = i_worker;}
        }
        g[gt.wG(p)] = (short)min_worker ;

        double [] obj = objective.getTotalObjective(g,0,cc.ptb);

        // 基于负数目标值的判断（越大越好）
        if( obj [1]<= startObj[1] && obj [0]<= startObj[0]){
            System.arraycopy(gBefore, 0, g, 0, gBefore.length);
            // 不再需要 return false
        } else {
            count++;
            // 不再需要 return true
        }
    }

    public void vns_Change(IChromosome chromosome, FMSGeneTool gt,ThreadCache cc){
        //在 WAC 中随机选择一台有多个备选工人的机器，然后为这台机器选择工人负载最小的工人。
        short []g = getGene(chromosome);
        short [] gBefore = Arrays.copyOf(g,g.length);
        RandomGenerator rg = this.m_configuration.getRandomGenerator();
        double [] startObj = objective.getTotalObjective(g,0,cc.ptb);
        int p = rg.nextInt(g.length/3),step = 0;
        short part_id = g[gt.oG(p)];
        for(int i=0; i<p; i++) if(part_id == g[gt.oG(i)]) step++;
        step += geneTool.partManager.getPartStartProcess(part_id);
        FMSResource dev = geneTool.deviceManager.getDevice(geneTool.getPartInfo(part_id)
                .processes.get(step).operations.get(g[gt.mG(p)]).i_device);

        double minFa = 100000; int min_worker = 0;
        for(FMSWorker worker:dev.workers){
            int i_worker = cc.ptb.dTimetable.getWorkerTimetable().manager.getWorkerIndex(worker);
            if (minFa < worker.fgrate) {minFa = worker.fgrate; min_worker = i_worker;}
        }
        g[gt.wG(p)] = (short)min_worker ;

        double [] obj = objective.getTotalObjective(g,0,cc.ptb);
        if( obj[2] <= startObj[2]){
            System.arraycopy(gBefore, 0, g, 0, gBefore.length);
            // 不再需要 return false
        } else {
            count++;
            // 不再需要 return true
        }
    }

    /**
     * 能耗优化邻域：
     * 1. 找到额定加工功率(workpower)最大的机器
     * 2. 找到该机器上耗时最长的工序 (能耗贡献最大)
     * 3. 将该工序替换为可选集合中加工功率最小的机器
     * 4. 随机分配工人
     */


    protected short[] getGene(IChromosome chromosome){
        FixedShortGeneImpl gene = (FixedShortGeneImpl) chromosome.getGene(geneOperateIndex);
        short[] g = gene.mappingAllele();
        return g;
    }

    protected  long getTotalTime(final PartTimetable ptb, final short[] genes,ThreadCache cc)
    {
        cc.ptb.reset();
        final int processesCount = genes.length/3;
        for(int i=0; i<processesCount; i++)
        {
            int i_part = genes[geneTool.oG(i)];
            int i_operation = genes[geneTool.mG(i)];
            int i_worker=genes[i];
            cc.ptb.executeOrder(i_part, i_operation,i_worker);
        }

        return cc.ptb.getEndtime();
    }

    private void swapGeneValues(short[] gene, int index1, int index2) {
        short temp = gene[index1];
        gene[index1] = gene[index2];
        gene[index2] = temp;
    }

    private void maintainRelativeOrder(short[] gene, FMSGeneTool geneTool, int partIndex1, int partIndex2) {
        if (partIndex1 < partIndex2) {
            adjustRelativeOrder(gene, geneTool, partIndex2, partIndex1);
            adjustRelativeOrder(gene, geneTool, partIndex1, partIndex2);
        } else {
            adjustRelativeOrder(gene, geneTool, partIndex1, partIndex2);
            adjustRelativeOrder(gene, geneTool, partIndex2, partIndex1);
        }
    }

    private void adjustRelativeOrder(short[] gene, FMSGeneTool geneTool, int startIndex, int endIndex) {
        short targetPart = gene[geneTool.getPartIndex(startIndex)];
        int targetWorkerIndex = geneTool.wG(startIndex);
        int targetMachineIndex = geneTool.mG(startIndex);
        int currentIndex = startIndex;

        for (int i = startIndex - 1; i > endIndex; i--) {
            if (gene[geneTool.getPartIndex(i)] == targetPart) {
                swapGeneValues(gene, geneTool.mG(currentIndex), geneTool.mG(i));
                swapGeneValues(gene, geneTool.wG(currentIndex), geneTool.wG(i));
                currentIndex = i;
            }
        }

        swapGeneValues(gene, geneTool.mG(currentIndex), targetMachineIndex);
        swapGeneValues(gene, geneTool.wG(currentIndex), targetWorkerIndex);
    }
}
