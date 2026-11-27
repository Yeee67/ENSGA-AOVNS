package cc.c3q.algo.evolve.fms.run;

import java.io.BufferedWriter;
import java.io.FileInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import org.jgap.IChromosome;

import cc.c3q.algo.evolve.fms.bean.FMSCalcResult2;
import cc.c3q.algo.evolve.fms.nsga.ctrl.ANSGA3AOVNS;
import cc.c3q.algo.evolve.fms.nsga.svc.NsgaObjectiveThree;
import cc.c3q.algo.evolve.fms.nsga.svc.NsgaPartTimetable;
import cc.c3q.algo.evolve.fms.nsga.svc.TextConfigExt2;
import cc.c3q.algo.evolve.fms.svc.FMSGeneTool;
import cc.c3q.algo.evolve.fms.svc.FMSJsonConfig;

/**
 * Command line entry point of ENSGA-AOVNS.
 *
 * <pre>
 *   java cc.c3q.algo.evolve.fms.run.EnsgaAovnsRunner \
 *        -i data/0DAFJS26.txt -p 100 -g 200 -o results
 * </pre>
 *
 * Options:
 * <ul>
 *   <li>{@code -i, --instance} instance file (the 0DAFJS*.txt format), required;</li>
 *   <li>{@code -p, --population} population size, default 100;</li>
 *   <li>{@code -g, --generations} number of generations, default 200;</li>
 *   <li>{@code -o, --output} output directory, default {@code results};</li>
 *   <li>{@code -h, --help} print this message.</li>
 * </ul>
 *
 * The Q-learning agent must be listening on http://127.0.0.1:5000 before the run
 * (see python_server/README.md). If the server is unreachable the algorithm keeps
 * running but the neighbourhood selection is no longer adaptive.
 */
public final class EnsgaAovnsRunner
{
	/** Objective names, in the order produced by {@link NsgaObjectiveThree}. */
	private static final String[] OBJECTIVE_NAMES = { "makespan", "total_energy", "max_fatigue" };

	private EnsgaAovnsRunner() {}

	public static void main(String[] args) throws Exception
	{
		Config cfg;
		try
		{
			cfg = Config.parse(args);
		}
		catch (IllegalArgumentException e)
		{
			System.err.println("error: " + e.getMessage());
			printUsage();
			System.exit(2);
			return;
		}
		if (cfg == null)
		{
			printUsage();
			return;
		}

		Path instance = Paths.get(cfg.instance).toAbsolutePath().normalize();
		if (!Files.isRegularFile(instance))
		{
			System.err.println("error: instance file not found: " + instance);
			System.exit(2);
			return;
		}

		// Same decoding path as the original experiment drivers.
		FMSJsonConfig.useInsert = false;
		FMSGeneTool geneTool;
		try (FileInputStream fis = new FileInputStream(instance.toFile()))
		{
			String json = new TextConfigExt2().getConfigJson(fis, "GBK", true, "0");
			geneTool = FMSJsonConfig.readConfig(json);
		}

		NsgaObjectiveThree objective = new NsgaObjectiveThree((NsgaPartTimetable) geneTool.pTimetable);

		System.out.println("======================================================");
		System.out.println("ENSGA-AOVNS");
		System.out.println("instance    : " + instance);
		System.out.println("parts       : " + geneTool.getPartCount());
		System.out.println("processes   : " + geneTool.getProcessCount());
		System.out.println("devices     : " + geneTool.deviceManager.getSize());
		System.out.println("workers     : " + geneTool.workerManager.getSize());
		System.out.println("population  : " + cfg.population);
		System.out.println("generations : " + cfg.generations);
		System.out.println("======================================================");

		long t0 = System.currentTimeMillis();
		FMSCalcResult2 result = new ANSGA3AOVNS(geneTool, objective, 3).calculate(cfg.population, cfg.generations);
		long elapsed = System.currentTimeMillis() - t0;

		Path csv = writeParetoCsv(instance, objective, result, cfg);
		double[] indicators = lastIndicators(result);
		System.out.println("------------------------------------------------------");
		System.out.println("HV          : " + (indicators.length > 0 ? indicators[0] : Double.NaN));
		System.out.println("Pareto size : " + (result.pareto == null ? 0 : result.pareto.size()));
		System.out.println("wall clock  : " + elapsed + " ms");
		System.out.println("Pareto front: " + csv);
		System.out.println("------------------------------------------------------");

		geneTool.threadManager.destroy();
		System.exit(0);
	}

	/** Writes the Pareto front (positive objective values) and returns the file path. */
	private static Path writeParetoCsv(Path instance, NsgaObjectiveThree objective,
			FMSCalcResult2 result, Config cfg) throws IOException
	{
		Path outDir = Paths.get(cfg.output).toAbsolutePath().normalize();
		Files.createDirectories(outDir);

		String baseName = instance.getFileName().toString();
		int dot = baseName.lastIndexOf('.');
		if (dot > 0) baseName = baseName.substring(0, dot);
		Path csv = outDir.resolve(String.format(Locale.ROOT, "%s_p%d_g%d.csv",
				baseName, cfg.population, cfg.generations));

		List<double[]> front = new ArrayList<double[]>();
		if (result.pareto != null)
		{
			for (IChromosome chromosome : result.pareto)
			{
				double[] obj = objective.getTotalObjective(chromosome);
				double[] positive = new double[obj.length];
				for (int i = 0; i < obj.length; i++) positive[i] = -obj[i];
				front.add(positive);
			}
		}

		try (BufferedWriter writer = Files.newBufferedWriter(csv, StandardCharsets.UTF_8))
		{
			writer.write(String.join(",", OBJECTIVE_NAMES));
			writer.newLine();
			for (double[] row : front)
			{
				StringBuilder sb = new StringBuilder();
				for (int i = 0; i < row.length; i++)
				{
					if (i > 0) sb.append(',');
					sb.append(String.format(Locale.ROOT, "%.4f", row[i]));
				}
				writer.write(sb.toString());
				writer.newLine();
			}
		}
		return csv;
	}

	private static double[] lastIndicators(FMSCalcResult2 result)
	{
		if (result == null || result.data == null || result.data.isEmpty()) return new double[0];
		double[] indicators = result.data.get(result.data.size() - 1).indicates;
		return indicators == null ? new double[0] : indicators;
	}

	private static void printUsage()
	{
		System.out.println("Usage: EnsgaAovnsRunner -i <instance.txt> [-p population] [-g generations] [-o outputDir]");
		System.out.println("  -i, --instance     one of the 0DAFJS*.txt instance files (required)");
		System.out.println("  -p, --population   population size (default 100)");
		System.out.println("  -g, --generations  number of generations (default 200)");
		System.out.println("  -o, --output       output directory for the Pareto CSV (default results)");
		System.out.println("  -h, --help         show this message");
	}

	/** Parsed command line options. */
	private static final class Config
	{
		String instance;
		int population = 100;
		int generations = 200;
		String output = "results";

		static Config parse(String[] args)
		{
			Config cfg = new Config();
			for (int i = 0; i < args.length; i++)
			{
				String arg = args[i];
				if ("-h".equals(arg) || "--help".equals(arg)) return null;
				else if ("-i".equals(arg) || "--instance".equals(arg)) cfg.instance = value(args, ++i, arg);
				else if ("-p".equals(arg) || "--population".equals(arg)) cfg.population = positiveInt(value(args, ++i, arg), arg);
				else if ("-g".equals(arg) || "--generations".equals(arg)) cfg.generations = positiveInt(value(args, ++i, arg), arg);
				else if ("-o".equals(arg) || "--output".equals(arg)) cfg.output = value(args, ++i, arg);
				else throw new IllegalArgumentException("unknown option: " + arg);
			}
			if (cfg.instance == null) throw new IllegalArgumentException("missing -i/--instance");
			return cfg;
		}

		private static String value(String[] args, int index, String option)
		{
			if (index >= args.length) throw new IllegalArgumentException("missing value for " + option);
			return args[index];
		}

		private static int positiveInt(String text, String option)
		{
			try
			{
				int value = Integer.parseInt(text);
				if (value <= 0) throw new NumberFormatException("not positive");
				return value;
			}
			catch (NumberFormatException e)
			{
				throw new IllegalArgumentException(option + " expects a positive integer, got: " + text);
			}
		}
	}

}
