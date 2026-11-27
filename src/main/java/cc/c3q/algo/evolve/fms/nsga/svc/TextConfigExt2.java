package cc.c3q.algo.evolve.fms.nsga.svc;

import java.io.BufferedReader;
import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.lang.reflect.Array;
import java.nio.charset.Charset;
import java.util.*;

import org.jgap.Chromosome;
import org.jgap.Configuration;
import org.jgap.Gene;
import org.jgap.InvalidConfigurationException;

import cc.c3q.algo.evolve.fms.svc.FMSGeneTool;
import cc.c3q.algo.evolve.fms.svc.FMSJsonConfig;
import cc.c3q.algo.evolve.fms.tool.Tool;

public class TextConfigExt2
{
	public static final long expectSign = 13346013;
	public String DvName = "Dv", JobName = "Job",Workname="Worker";
	public String getConfigJson(String filePath, String encoding) throws IOException
	{
		return getConfigJson(filePath, encoding, true);
	}
	public String getConfigJson(String filePath, String encoding, boolean ext) throws IOException
	{
		FileInputStream in = new FileInputStream(new File(filePath));
		return getConfigJson(in, encoding, ext);
	}
	public String getConfigJson(String text, boolean ext) throws IOException
	{
		String csn = Charset.defaultCharset().name();
		ByteArrayInputStream in = new ByteArrayInputStream(text.getBytes(csn));
		return getConfigJson(in, csn, ext);
	}
	public String getConfigJson(InputStream in, String encoding, boolean ext) throws IOException
	{
		Reader reader = new Reader(in, encoding);
		int jobCount = reader.readInt();
		int deviceCount = reader.readInt();
		//double avgOperte = reader.readDouble();
		
		HashMap<String, Object> config = new HashMap<String, Object>();
		config.put("type", 2);
		
		HashMap<String, Object> device = new HashMap<String, Object>();
		for(int i=1; i<=deviceCount; i++) device.put(DvName+i, 1);
		config.put("resource", device);
		
		ArrayList<Map<String,?>> missions = new ArrayList<Map<String,?>>(1);
		config.put("missions", missions);
		
		HashMap<String, Object> mission = new HashMap<String, Object>();
		ArrayList<Map<String,Object>> orders = new ArrayList<Map<String,Object>>(jobCount);
		mission.put("name", "");
		mission.put("type", 1);
		mission.put("expect", expectSign);
		mission.put("orders", orders);
		for(int i=1; i<=jobCount; i++)
		{
			reader.nextLine();
			int processCount = reader.readInt();
			
			HashMap<String, Object> order = new HashMap<String, Object>();
			ArrayList<Map<String,?>> processes = new ArrayList<Map<String,?>>(processCount);
			order.put("count", 1);
			order.put("product", JobName+i);
			order.put("processes", processes);
			for(int j=1; j<=processCount; j++)
			{
				HashMap<String, Integer> process = new HashMap<String, Integer>();
				int operationCount = reader.readInt();
				for(int k=1; k<=operationCount; k++)
				{
					int device_id = reader.readInt();
					int time = reader.readInt();
					process.put(DvName+device_id, time);
				}
				processes.add(process);
			}
			orders.add(order);
		}
		missions.add(mission);
		
		if(ext) {
			reader.nextLine();
			int jCount = reader.readInt();
			reader.nextLine();
			for(int i=0; i<jCount; i++)
			{
				int count = reader.readInt();
				orders.get(i).put("count", count);
			}
			reader.nextLine();
			
			int wsCount = reader.readInt();
			long[][] ws = new long[wsCount][wsCount];
			for(int i=0; i<wsCount; i++)
			{
				reader.nextLine();
				for(int j=0; j<wsCount; j++) ws[i][j] = reader.readLong();
			}
			config.put("wstime", ws);
			
			reader.nextLine();
			int dvCount = reader.readInt();
			Object[][] devices = new Object[dvCount][];
			for(int i=0; i<dvCount; i++)
			{
				reader.nextLine();
				int index = reader.readInt();	//数据集里面从1开始
				int type = reader.readInt();	//数据集里面从1开始
				long delay = 0;
				int workshop = reader.readInt() - 1;	//数据集里面从1开始
				double workpower = reader.readDouble();
				double freepower = reader.readDouble();
				String dtype = DvName+type;
				String dname = dtype + (char)('a'+index-1);
				devices[i] =  new Object[] {dtype, dname, delay, workshop, workpower, freepower};
			}
			config.put("resource-exists", devices);
			config.remove("resource");
			
			long[][] dd = new long[dvCount][dvCount];
			for(int i=0; i<dvCount; i++)
			{
				reader.nextLine();
				for(int j=0; j<dvCount; j++) dd[i][j] = reader.readLong();
			}
			config.put("dttime", dd);
			reader.nextLine();
			
			long expectTime = reader.readLong();
			mission.put("expect", expectTime);
			reader.readDouble();	//deliverPower
		}
		return Tool.jf.toJson(config);
	}

	public String getConfigJson(InputStream in, String encoding, boolean ext,String tag) throws IOException{

		Reader reader = new Reader(in, encoding);
		int Tol_processCount = reader.readInt();
		int Tol_PreRelations = reader.readInt();
		int Tol_deviceCount = reader.readInt();
		int Tol_workerCount=reader.readInt();

		HashMap<String, Object> config = new HashMap<String, Object>();
		config.put("type", 2);

		ArrayList<Map<String,?>> missions = new ArrayList<Map<String,?>>(1);
		config.put("missions", missions);

		short [][] precedenceRelations=new short[Tol_PreRelations][2] ;
		for(int i=0;i<Tol_PreRelations;i++){ //以map读入优先关系
			reader.nextLine();
			precedenceRelations[i][0] = (short)reader.readInt();
			precedenceRelations[i][1] = (short)reader.readInt();
		}


		ArrayList<Map<String, Object>> allProcess = new ArrayList<Map<String, Object>>(Tol_processCount);
		for (int i = 0; i < Tol_processCount; i++) {
			reader.nextLine();
			int machineCount = reader.readInt();
			HashMap<String, Object> process = new HashMap<String, Object>();
			for (int j = 0; j < machineCount; j++) {
				String machine = DvName+reader.readInt();
				long processingTime = reader.readLong();
				process.put(machine, processingTime);
			}
			allProcess.add(process);
		}
		double[][] devices = new double[Tol_deviceCount][2];
		reader.nextLine();
		for (int i = 0; i < Tol_deviceCount; i++) devices[i][0] = reader.readDouble();
		reader.nextLine();
		for (int i = 0; i < Tol_deviceCount; i++) devices[i][1] = reader.readDouble();
		HashMap<String, Object[]> resources = new HashMap<String, Object[]>();
		for(int i=0; i<devices.length; i++){
			resources.put(DvName+i, new Object[]{1, 0, 0, devices[i][0], devices[i][1]});
		}
		config.put("resource", resources);

		int[] preCount = new int[Tol_processCount];
		for(short []line : precedenceRelations) preCount[line[1]]++;

		int processFill = 0;
		int[] processid = new int[Tol_processCount];
		Arrays.fill(processid,-1);
		for(int k=0; k<preCount.length; k++)
		{
			if(preCount[k] == 1) continue;
			processid[k] = missions.size();
			processFill++;

			HashMap<String, Object> mission = new HashMap<String, Object>();
			missions.add(mission);
			ArrayList<Map<String, Object>> orders = new ArrayList<Map<String, Object>>();
			mission.put("name", "");
			mission.put("type", 1);
			mission.put("expect", expectSign);
			mission.put("orders", orders);

			HashMap<String, Object> order = new HashMap<String, Object>();
			orders.add(order);
			ArrayList<Map<String, ?>> processes = new ArrayList<Map<String, ?>>();
			order.put("count", 1);
			order.put("product", JobName+processid[k]);
			order.put("processes", processes);

			Map<String, Object> process = allProcess.get(k);
			processes.add(process);
			ArrayList<Short> preprocess = new ArrayList<Short>();
			process.put("prejob", preprocess);

			for(short []row : precedenceRelations) if(row[1] == k) preprocess.add(row[0]);
		}
		while(processFill != processid.length) {
			for (short[] line : precedenceRelations) {
				if (processid[line[1]] != -1) continue;
				if (processid[line[0]] == -1) continue;
				processid[line[1]] = processid[line[0]];
				processFill++;
				//System.out.println(String.format("%d %d %d", processid[line[0]], line[0], line[1]));
				ArrayList<Map<String, Object>> orders = (ArrayList<Map<String, Object>>) missions.get(processid[line[0]]).get("orders");
				ArrayList<Map<String, ?>> processes = (ArrayList<Map<String, ?>>) orders.get(0).get("processes");
				Map<String, Object> process = allProcess.get(line[1]);
				processes.add(process);
				ArrayList<Short> preprocess = new ArrayList<Short>();
				preprocess.add(line[0]);
				process.put("prejob", preprocess);
			}
		}
		for(int k=0; k<missions.size(); k++)
		{
			Map<String, ?> mission = missions.get(k);
			ArrayList<Map<String, Object>> orders = (ArrayList<Map<String, Object>>) mission.get("orders");
			ArrayList<Map<String, ?>> processes = (ArrayList<Map<String, ?>>) orders.get(0).get("processes");
			for(Map<String, ?> process : processes)
			{
				ArrayList<Short> preprocess = (ArrayList<Short>) process.get("prejob");
				ArrayList<Integer> prejob = new ArrayList<Integer>();
				for(short oid : preprocess) if(processid[oid] != k) prejob.add(processid[oid]);
				((Map<String, Object>)process).put("prejob", prejob);
			}
		}

		Map<String, ArrayList<Object>> workerMachine = new HashMap<String, ArrayList<Object>>(Tol_workerCount);
		for (int i = 0; i < Tol_workerCount; i++) {
			reader.nextLine();
			int workMacCount = reader.readInt();
			String i_Workname = Workname+i;
			ArrayList<Object> workMac = new ArrayList<Object>();
			for (int j = 0; j < workMacCount; j++) {
				int machineId = reader.readInt();
				workMac.add(DvName+machineId);
			}
			workerMachine.put(i_Workname, workMac);
		}
		reader.nextLine();
		for (int i = 0; i < Tol_workerCount; i++){
			double fatigueValue = reader.readDouble();
			String i_Workname = Workname+i;
			ArrayList<Object> workMac = workerMachine.get(i_Workname);
			workMac.add(fatigueValue);
		}
		// 工人效率
		reader.nextLine();
		for (int i = 0; i < Tol_workerCount; i++){
			double workerEffect = reader.readDouble();
			String i_Workname = Workname + i;
			ArrayList<Object> workMac = workerMachine.get(i_Workname);
			workMac.add(workerEffect);
		}
		// 取工人恢复因子
		reader.nextLine();
		for (int i = 0; i < Tol_workerCount; i++){
			double workerμ = reader.readDouble();
			String i_Workname = Workname + i;
			ArrayList<Object> workMac = workerMachine.get(i_Workname);
			workMac.add(workerμ);
		}

		config.put("Workers", workerMachine);
		return Tool.jf.toJson(config);
	}


	public static class ConfigInfo
	{
		public int shopCont = 0;
		public int partCount = 0;
		public int processCount = 0;
		public int deviceCount = 0;
		public long expectTime = 0;
		public void getInfo(String jsonText)
		{
			FMSJsonConfig.useInsert = false;
			FMSGeneTool geneTool = FMSJsonConfig.readConfig(jsonText);
			Configuration conf = new Configuration();
			Chromosome sample = null;
			try {
				sample = new Chromosome(conf, new Gene[] {geneTool.getDefaultGenes(conf)});
			} catch (InvalidConfigurationException e) {
				throw new IllegalStateException(e);
			}
			shopCont = geneTool.deviceManager.getWS().length;
			partCount = geneTool.getPartCount();
			processCount = geneTool.getProcessCount();
			deviceCount = geneTool.deviceManager.getSize();
			expectTime = geneTool.getTotalTime(sample) / deviceCount;
			
			geneTool.threadManager.destroy();
		}
	}
	
	public static class Reader
	{
		protected BufferedReader reader;
		protected StringTokenizer tokenizer;
		public Reader(InputStream in, String encoding) throws IOException
		{
			reader = new BufferedReader(new InputStreamReader(in, encoding));
			nextLine();
		}
		public void nextLine() throws IOException
		{
			do{
				tokenizer = new StringTokenizer(reader.readLine());
			} while(!tokenizer.hasMoreTokens());
		}
		public String read() throws NoSuchElementException
		{
			return tokenizer.nextToken();
		}
		public int readInt() throws NumberFormatException
		{
			return Integer.parseInt(read());
		}
		public long readLong() throws NumberFormatException
		{
			return Long.parseLong(read());
		}
		public double readDouble() throws NumberFormatException
		{
			return Double.parseDouble(read());
		}
	}

}
