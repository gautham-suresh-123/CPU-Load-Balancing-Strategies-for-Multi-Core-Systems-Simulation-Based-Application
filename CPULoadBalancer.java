import java.applet.*;
import java.awt.*;
import java.awt.event.*;
import java.util.*;

@SuppressWarnings("deprecation")
public class CPULoadBalancer extends Applet implements ActionListener {

    // ── Data ──────────────────────────────────
    String[] pid    = new String[10];
    int[]    bt     = new int[10];
    int[]    at     = new int[10];
    int[]    pr     = new int[10];
    int[]    st     = new int[10];
    int[]    ft     = new int[10];
    int[]    tat    = new int[10];
    int[]    wt     = new int[10];
    int[]    core   = new int[10];
    int      n      = 4;

    String[] gPid   = new String[200];
    int[]    gStart = new int[200];
    int[]    gEnd   = new int[200];
    int      gCount = 0;

    double avgWT = 0, avgTAT = 0;
    int    util  = 0;
    double sigma = 0;
    int[]  cLoad = new int[4];
    int    numCoresResult = 4;
    String algoResult = "", lbResult = "";
    boolean simDone = false;

    // GUI
    TextField   tfN, tfQ;
    TextField[] tfBT, tfAT, tfPR;
    Choice      choAlgo, choLB, choCores;
    Button      btnGen, btnRun, btnRand;
    Label       lblStatus;
    Panel       procPanel;
    ResultPanel resultPanel;

    static final Color[] PCOLORS = {
        new Color(79,  70,  229), new Color(5,   150, 105),
        new Color(217, 119, 6),   new Color(220, 38,  38),
        new Color(124, 58,  237), new Color(8,   145, 178),
        new Color(190, 24,  93),  new Color(101, 163, 13),
        new Color(234, 88,  12),  new Color(13,  148, 136)
    };

    // ═════════════════════════════════════════
    //  RESULT PANEL
    // ═════════════════════════════════════════
    class ResultPanel extends Panel implements Scrollable {
        private int preferredH = 800;

        ResultPanel() {
            setBackground(new Color(248, 249, 255));
        }

        public void setPreferredH(int h) {
            this.preferredH = h;
        }

        @Override
        public Dimension getPreferredSize() {
            return new Dimension(600, preferredH);
        }

        @Override
        public void paint(Graphics g) {
            Graphics2D g2 = (Graphics2D) g;
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING,
                                RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING,
                                RenderingHints.VALUE_TEXT_ANTIALIAS_ON);

            int W = getWidth();

            if (!simDone) {
                g2.setColor(new Color(150, 150, 200));
                g2.setFont(new Font("Arial", Font.ITALIC, 14));
                g2.drawString("Run a simulation to see results here.", 20, 40);
                return;
            }

            int y = 10;
            y = drawMetrics(g2, y, W);
            y = drawCoreLoadChart(g2, y, W);
            y = drawGanttChart(g2, y, W);
            y = drawProcessTable(g2, y, W);
            setPreferredH(y + 30);
        }

        // ── 1. Metrics ──────────────────────
        int drawMetrics(Graphics2D g, int y, int W) {
            // Background card
            g.setColor(new Color(79, 70, 229));
            g.fillRoundRect(8, y, W - 16, 128, 12, 12);

            // Title
            g.setColor(Color.WHITE);
            g.setFont(new Font("Arial", Font.BOLD, 13));
            g.drawString("PERFORMANCE METRICS", 18, y + 20);

            // Divider
            g.setColor(new Color(150, 140, 255));
            g.drawLine(18, y + 26, W - 18, y + 26);

            g.setFont(new Font("Arial", Font.PLAIN, 12));
            g.setColor(Color.WHITE);

            int c1 = 18, c2 = W / 2 + 10;
            int ry = y + 44, rg = 22;

            g.drawString("Algorithm       : " + algoResult,                          c1, ry);
            g.drawString("LB Strategy     : " + lbResult,                            c2, ry); ry += rg;
            g.drawString("Avg Waiting Time : " + String.format("%.2f ms", avgWT),    c1, ry);
            g.drawString("Avg Turnaround   : " + String.format("%.2f ms", avgTAT),   c2, ry); ry += rg;
            g.drawString("CPU Utilization  : " + util + "%",                         c1, ry);
            g.drawString("Load Imbalance   : " + sigma + " (sigma)",                 c2, ry); ry += rg;
            g.drawString("No. of Processes : " + n,                                  c1, ry);
            g.drawString("No. of Cores     : " + numCoresResult,                     c2, ry);

            return y + 140;
        }

        // ── 2. Core Load Bar Chart ───────────
        int drawCoreLoadChart(Graphics2D g, int y, int W) {
            // Section title
            g.setColor(new Color(30, 30, 80));
            g.setFont(new Font("Arial", Font.BOLD, 13));
            g.drawString("CORE LOAD DISTRIBUTION", 8, y + 18);

            int barH    = 30;
            int barGap  = 10;
            int labelW  = 60;
            int valueW  = 45;
            int chartX  = labelW + 10;
            int chartW  = W - chartX - valueW - 20;
            int maxLoad = 1;
            for (int i = 0; i < numCoresResult; i++)
                if (cLoad[i] > maxLoad) maxLoad = cLoad[i];

            for (int c = 0; c < numCoresResult; c++) {
                int by = y + 26 + c * (barH + barGap);

                // Core label
                g.setColor(new Color(30, 30, 80));
                g.setFont(new Font("Arial", Font.BOLD, 11));
                g.drawString("Core " + c, 8, by + barH / 2 + 4);

                // Background track
                g.setColor(new Color(220, 222, 240));
                g.fillRoundRect(chartX, by, chartW, barH, 8, 8);

                // Filled bar
                int bw = (int)((cLoad[c] * 1.0 / maxLoad) * chartW);
                Color barColor;
                float ratio = cLoad[c] * 1.0f / maxLoad;
                if      (ratio > 0.85f) barColor = new Color(220, 38,  38);
                else if (ratio > 0.55f) barColor = new Color(217, 119, 6);
                else                    barColor = new Color(79,  70,  229);
                g.setColor(barColor);
                if (bw > 0) g.fillRoundRect(chartX, by, bw, barH, 8, 8);

                // Load text inside bar
                g.setColor(Color.WHITE);
                g.setFont(new Font("Arial", Font.BOLD, 11));
                if (bw > 30) g.drawString(cLoad[c] + " u", chartX + 6, by + barH / 2 + 4);

                // Value outside bar
                g.setColor(new Color(30, 30, 80));
                g.setFont(new Font("Arial", Font.PLAIN, 11));
                g.drawString(cLoad[c] + " units", chartX + bw + 6, by + barH / 2 + 4);
            }

            return y + 26 + numCoresResult * (barH + barGap) + 16;
        }

        // ── 3. Gantt Chart ───────────────────
        int drawGanttChart(Graphics2D g, int y, int W) {
            // Section title
            g.setColor(new Color(30, 30, 80));
            g.setFont(new Font("Arial", Font.BOLD, 13));
            g.drawString("GANTT CHART", 8, y + 18);

            // Build color map per process
            Map<String, Color> colorMap = new LinkedHashMap<>();
            for (int i = 0; i < n; i++)
                colorMap.put(pid[i], PCOLORS[i % PCOLORS.length]);

            // Group gantt entries by core
            Map<Integer, java.util.List<Integer>> coreGantt = new LinkedHashMap<>();
            for (int c = 0; c < numCoresResult; c++) coreGantt.put(c, new ArrayList<>());
            for (int gi = 0; gi < gCount; gi++) {
                int cid = 0;
                for (int i = 0; i < n; i++)
                    if (pid[i].equals(gPid[gi])) { cid = core[i]; break; }
                coreGantt.get(cid).add(gi);
            }

            // Time range
            int maxTime = 1;
            for (int gi = 0; gi < gCount; gi++)
                if (gEnd[gi] > maxTime) maxTime = gEnd[gi];

            int labelW  = 60;
            int chartX  = labelW + 10;
            int chartW  = W - chartX - 20;
            int rowH    = 34;
            int rowGap  = 14;
            int tickH   = 14;
            int curY    = y + 26;

            for (int c = 0; c < numCoresResult; c++) {
                java.util.List<Integer> entries = coreGantt.get(c);

                // Core label
                g.setColor(new Color(30, 30, 80));
                g.setFont(new Font("Arial", Font.BOLD, 11));
                g.drawString("Core " + c, 8, curY + rowH / 2 + 4);

                // Row background
                g.setColor(new Color(235, 237, 250));
                g.fillRoundRect(chartX, curY, chartW, rowH, 6, 6);

                // Row border
                g.setColor(new Color(180, 185, 220));
                g.drawRoundRect(chartX, curY, chartW, rowH, 6, 6);

                if (entries.isEmpty()) {
                    g.setColor(new Color(160, 160, 200));
                    g.setFont(new Font("Arial", Font.ITALIC, 11));
                    g.drawString("IDLE", chartX + chartW / 2 - 14, curY + rowH / 2 + 4);
                } else {
                    for (int gi : entries) {
                        int bx = chartX + (int)(gStart[gi] * 1.0 / maxTime * chartW);
                        int bw = Math.max(2, (int)((gEnd[gi] - gStart[gi]) * 1.0 / maxTime * chartW));

                        // Block background
                        Color pc = colorMap.getOrDefault(gPid[gi], Color.GRAY);
                        g.setColor(pc);
                        g.fillRoundRect(bx, curY + 2, bw, rowH - 4, 6, 6);

                        // Block border
                        g.setColor(pc.darker());
                        g.drawRoundRect(bx, curY + 2, bw, rowH - 4, 6, 6);

                        // Process label
                        if (bw > 16) {
                            g.setColor(Color.WHITE);
                            g.setFont(new Font("Arial", Font.BOLD, 10));
                            String lbl = bw > 30 ? gPid[gi] : gPid[gi].substring(0, 1);
                            int tx = bx + bw / 2 - g.getFontMetrics().stringWidth(lbl) / 2;
                            g.drawString(lbl, tx, curY + rowH / 2 + 4);
                        }
                    }

                    // Time markers below row
                    g.setColor(new Color(80, 80, 120));
                    g.setFont(new Font("Arial", Font.PLAIN, 10));
                    Set<Integer> drawn = new HashSet<>();
                    for (int gi : entries) {
                        // Start tick
                        if (!drawn.contains(gStart[gi])) {
                            int tx = chartX + (int)(gStart[gi] * 1.0 / maxTime * chartW);
                            g.setColor(new Color(130, 130, 180));
                            g.drawLine(tx, curY + rowH, tx, curY + rowH + 5);
                            g.setColor(new Color(60, 60, 120));
                            g.drawString(String.valueOf(gStart[gi]), tx - 3, curY + rowH + tickH);
                            drawn.add(gStart[gi]);
                        }
                        // End tick
                        if (!drawn.contains(gEnd[gi])) {
                            int tx = chartX + (int)(gEnd[gi] * 1.0 / maxTime * chartW);
                            g.setColor(new Color(130, 130, 180));
                            g.drawLine(tx, curY + rowH, tx, curY + rowH + 5);
                            g.setColor(new Color(60, 60, 120));
                            g.drawString(String.valueOf(gEnd[gi]), tx - 3, curY + rowH + tickH);
                            drawn.add(gEnd[gi]);
                        }
                    }
                }

                curY += rowH + rowGap + tickH;
            }

            // Legend
            curY += 6;
            g.setFont(new Font("Arial", Font.BOLD, 11));
            g.setColor(new Color(30, 30, 80));
            g.drawString("Legend:", chartX, curY + 12);
            int lx = chartX + 55;
            for (int i = 0; i < n; i++) {
                g.setColor(PCOLORS[i % PCOLORS.length]);
                g.fillRoundRect(lx, curY, 14, 14, 4, 4);
                g.setColor(new Color(30, 30, 80));
                g.setFont(new Font("Arial", Font.PLAIN, 11));
                g.drawString(pid[i], lx + 17, curY + 12);
                lx += 44;
            }

            return curY + 28;
        }

        // ── 4. Process Table ─────────────────
        int drawProcessTable(Graphics2D g, int y, int W) {
            // Section title
            g.setColor(new Color(30, 30, 80));
            g.setFont(new Font("Arial", Font.BOLD, 13));
            g.drawString("PROCESS SCHEDULING TABLE", 8, y + 18);

            String[] headers = {"Proc","BT","AT","PR","Start","Finish","TAT","WT","Core"};
            int[]    colW    = {44, 34, 34, 34, 44, 50, 34, 34, 40};

            // Compute total table width
            int totalW = 0;
            for (int w : colW) totalW += w + 6;
            int tx = 8;
            int rowH = 22;
            int ty   = y + 28;

            // Header row
            g.setColor(new Color(79, 70, 229));
            g.fillRoundRect(tx, ty, totalW, rowH, 6, 6);
            g.setColor(Color.WHITE);
            g.setFont(new Font("Arial", Font.BOLD, 11));
            int cx = tx + 4;
            for (int i = 0; i < headers.length; i++) {
                g.drawString(headers[i], cx, ty + rowH / 2 + 4);
                cx += colW[i] + 6;
            }
            ty += rowH;

            // Data rows
            for (int i = 0; i < n; i++) {
                Color rowBg = (i % 2 == 0)
                        ? new Color(240, 242, 255)
                        : new Color(255, 255, 255);
                g.setColor(rowBg);
                g.fillRect(tx, ty, totalW, rowH);

                // Left accent strip in process color
                g.setColor(PCOLORS[i % PCOLORS.length]);
                g.fillRect(tx, ty, 4, rowH);

                g.setColor(new Color(220, 222, 240));
                g.drawRect(tx, ty, totalW, rowH);

                String[] vals = {
                    pid[i],
                    String.valueOf(bt[i]),
                    String.valueOf(at[i]),
                    String.valueOf(pr[i]),
                    String.valueOf(st[i]),
                    String.valueOf(ft[i]),
                    String.valueOf(tat[i]),
                    String.valueOf(wt[i]),
                    "C" + core[i]
                };

                g.setColor(new Color(30, 30, 80));
                g.setFont(new Font("Arial", Font.PLAIN, 11));
                cx = tx + 8;
                for (int j = 0; j < vals.length; j++) {
                    g.drawString(vals[j], cx, ty + rowH / 2 + 4);
                    cx += colW[j] + 6;
                }
                ty += rowH;
            }

            // Footer row — averages
            g.setColor(new Color(79, 70, 229));
            g.fillRoundRect(tx, ty, totalW, rowH + 4, 6, 6);
            g.setColor(Color.WHITE);
            g.setFont(new Font("Arial", Font.BOLD, 11));
            g.drawString(
                String.format("Avg Waiting Time = %.2f ms        Avg Turnaround Time = %.2f ms",
                    avgWT, avgTAT),
                tx + 8, ty + rowH / 2 + 5);

            return ty + rowH + 20;
        }
    }

    // ═════════════════════════════════════════
    //  INIT
    // ═════════════════════════════════════════
    public void init() {
        setSize(960, 700);
        setBackground(new Color(240, 244, 248));
        setLayout(new BorderLayout(6, 6));

        // Title bar
        Label title = new Label("  CPU Load Balancing Simulator", Label.LEFT);
        title.setFont(new Font("Arial", Font.BOLD, 17));
        title.setBackground(new Color(79, 70, 229));
        title.setForeground(Color.WHITE);
        add(title, BorderLayout.NORTH);

        // Left controls
        Panel left = new Panel(new GridLayout(0, 2, 5, 5));
        left.setBackground(new Color(240, 244, 248));

        left.add(lbl("Processes (1-10):")); tfN = new TextField("4", 4); left.add(tfN);

        left.add(lbl("Algorithm:"));
        choAlgo = new Choice();
        choAlgo.add("1. FCFS");
        choAlgo.add("2. SJF");
        choAlgo.add("3. Round Robin");
        choAlgo.add("4. Priority");
        choAlgo.add("5. MLQ");
        choAlgo.add("6. MLFQ");
        choAlgo.select(2);
        left.add(choAlgo);

        left.add(lbl("Load Balancing:"));
        choLB = new Choice();
        choLB.add("Round Robin");
        choLB.add("Least Loaded");
        choLB.add("Threshold");
        left.add(choLB);

        left.add(lbl("CPU Cores:"));
        choCores = new Choice();
        choCores.add("2 Cores");
        choCores.add("4 Cores");
        choCores.select(1);
        left.add(choCores);

        left.add(lbl("Time Quantum:")); tfQ = new TextField("4", 4); left.add(tfQ);

        btnGen  = btn("Build Table", new Color(79,  70,  229));
        btnRand = btn("Randomize",   new Color(5,   150, 105));
        btnRun  = btn("Run",         new Color(220, 38,  38));
        left.add(btnGen); left.add(btnRand);
        left.add(btnRun); left.add(lbl(""));

        procPanel = new Panel(new GridLayout(0, 4, 4, 4));
        procPanel.setBackground(new Color(240, 244, 248));
        buildTable(4);

        Panel leftWrap = new Panel(new BorderLayout(4, 4));
        leftWrap.setBackground(new Color(240, 244, 248));
        leftWrap.add(left, BorderLayout.NORTH);
        leftWrap.add(procPanel, BorderLayout.CENTER);
        add(leftWrap, BorderLayout.WEST);

        // Result panel with scroll
        resultPanel = new ResultPanel();
        ScrollPane scroll = new ScrollPane(ScrollPane.SCROLLBARS_AS_NEEDED);
        scroll.add(resultPanel);
        add(scroll, BorderLayout.CENTER);

        // Status bar
        lblStatus = new Label("  Ready. Set inputs and click Run.");
        lblStatus.setBackground(new Color(200, 210, 255));
        add(lblStatus, BorderLayout.SOUTH);
    }

    // ═════════════════════════════════════════
    //  BUILD TABLE
    // ═════════════════════════════════════════
    void buildTable(int count) {
        procPanel.removeAll();
        n = count;
        tfBT = new TextField[n];
        tfAT = new TextField[n];
        tfPR = new TextField[n];
        procPanel.add(lbl("Proc"));
        procPanel.add(lbl("BT"));
        procPanel.add(lbl("AT"));
        procPanel.add(lbl("PR"));
        Random r = new Random();
        for (int i = 0; i < n; i++) {
            procPanel.add(lbl("P" + (i + 1)));
            tfBT[i] = new TextField(String.valueOf(r.nextInt(9) + 1), 4);
            tfAT[i] = new TextField(String.valueOf(r.nextInt(5)), 4);
            tfPR[i] = new TextField(String.valueOf(r.nextInt(5) + 1), 4);
            procPanel.add(tfBT[i]);
            procPanel.add(tfAT[i]);
            procPanel.add(tfPR[i]);
        }
        procPanel.revalidate();
        procPanel.repaint();
    }

    // ═════════════════════════════════════════
    //  ACTION LISTENER
    // ═════════════════════════════════════════
    public void actionPerformed(ActionEvent e) {
        if (e.getSource() == btnGen) {
            int c = Math.max(1, Math.min(10, Integer.parseInt(tfN.getText().trim())));
            buildTable(c);
        } else if (e.getSource() == btnRand) {
            Random r = new Random();
            for (int i = 0; i < n; i++) {
                tfBT[i].setText(String.valueOf(r.nextInt(9) + 1));
                tfAT[i].setText(String.valueOf(r.nextInt(5)));
                tfPR[i].setText(String.valueOf(r.nextInt(5) + 1));
            }
        } else if (e.getSource() == btnRun) {
            simulate();
        }
    }

    // ═════════════════════════════════════════
    //  READ INPUT
    // ═════════════════════════════════════════
    void readInput() {
        for (int i = 0; i < n; i++) {
            pid[i] = "P" + (i + 1);
            bt[i]  = Integer.parseInt(tfBT[i].getText().trim());
            at[i]  = Integer.parseInt(tfAT[i].getText().trim());
            pr[i]  = Integer.parseInt(tfPR[i].getText().trim());
            st[i] = ft[i] = wt[i] = tat[i] = 0;
        }
        gCount = 0;
    }

    // ═════════════════════════════════════════
    //  SIMULATE
    // ═════════════════════════════════════════
    void simulate() {
        readInput();
        String algo = choAlgo.getSelectedItem();
        int    q    = Integer.parseInt(tfQ.getText().trim());
        int    cores= choCores.getSelectedIndex() == 0 ? 2 : 4;
        String lb   = choLB.getSelectedItem();

        int[] order = new int[n];
        for (int i = 0; i < n; i++) order[i] = i;

        if      (algo.startsWith("1")) doFCFS(order);
        else if (algo.startsWith("2")) doSJF(order);
        else if (algo.startsWith("3")) doRR(order, q);
        else if (algo.startsWith("4")) doPriority(order);
        else if (algo.startsWith("5")) doMLQ(order, q);
        else                           doMLFQ(order);

        doLoadBalance(order, cores, lb);

        // Compute metrics
        double sw = 0, st2 = 0; int mft = 0, tbt = 0;
        for (int i = 0; i < n; i++) {
            sw += wt[i]; st2 += tat[i];
            if (ft[i] > mft) mft = ft[i];
            tbt += bt[i];
        }
        avgWT  = sw  / n;
        avgTAT = st2 / n;
        util   = (int)((tbt * 100.0) / Math.max(mft, 1));
        cLoad  = new int[cores];
        for (int i = 0; i < n; i++) cLoad[core[i]] += bt[i];
        double al = 0; for (int c : cLoad) al += c; al /= cores;
        double vr = 0; for (int c : cLoad) vr += Math.pow(c - al, 2);
        sigma         = Math.round(Math.sqrt(vr / cores) * 10.0) / 10.0;
        numCoresResult = cores;
        algoResult     = algo;
        lbResult       = lb;
        simDone        = true;

        resultPanel.repaint();
        lblStatus.setText("  Done.  Algorithm: " + algo +
                          "  |  Strategy: " + lb +
                          "  |  Cores: " + cores +
                          "  |  Avg WT: " + String.format("%.2f", avgWT) + " ms");
    }

    // ═════════════════════════════════════════
    //  SCHEDULING ALGORITHMS
    // ═════════════════════════════════════════
    void doFCFS(int[] order) {
        sortByArrival(order);
        int time = 0;
        for (int i : order) {
            st[i]  = Math.max(time, at[i]);
            ft[i]  = st[i] + bt[i];
            tat[i] = ft[i] - at[i];
            wt[i]  = tat[i] - bt[i];
            addGantt(pid[i], st[i], ft[i]);
            time = ft[i];
        }
    }

    void doSJF(int[] order) {
        boolean[] done = new boolean[n];
        int time = 0, count = 0, idx = 0;
        while (count < n) {
            int sel = -1, minBT = Integer.MAX_VALUE;
            for (int i = 0; i < n; i++)
                if (!done[i] && at[i] <= time && bt[i] < minBT) { minBT = bt[i]; sel = i; }
            if (sel == -1) { time++; continue; }
            st[sel] = time; ft[sel] = time + bt[sel];
            tat[sel] = ft[sel] - at[sel]; wt[sel] = tat[sel] - bt[sel];
            addGantt(pid[sel], st[sel], ft[sel]);
            time = ft[sel]; done[sel] = true; order[idx++] = sel; count++;
        }
    }

    void doRR(int[] order, int q) {
        int[] rem = Arrays.copyOf(bt, n), stC = new int[n];
        Arrays.fill(stC, -1);
        Queue<Integer> ready = new LinkedList<>();
        sortByArrival(order);
        int time = 0, done = 0, idx = 0;
        while (idx < n && at[order[idx]] <= time) ready.add(order[idx++]);
        while (done < n) {
            if (ready.isEmpty()) { if (idx < n) { time = at[order[idx]]; ready.add(order[idx++]); } continue; }
            int i = ready.poll();
            if (stC[i] == -1) stC[i] = time;
            int run = Math.min(q, rem[i]);
            addGantt(pid[i], time, time + run);
            time += run; rem[i] -= run;
            while (idx < n && at[order[idx]] <= time) ready.add(order[idx++]);
            if (rem[i] > 0) ready.add(i);
            else { ft[i] = time; st[i] = stC[i]; tat[i] = ft[i] - at[i]; wt[i] = tat[i] - bt[i]; done++; }
        }
        Integer[] tmp = new Integer[n];
        for (int i = 0; i < n; i++) tmp[i] = i;
        Arrays.sort(tmp, Comparator.comparingInt(x -> ft[x]));
        for (int i = 0; i < n; i++) order[i] = tmp[i];
    }

    void doPriority(int[] order) {
        boolean[] done = new boolean[n];
        int time = 0, count = 0, idx = 0;
        while (count < n) {
            int sel = -1, minPR = Integer.MAX_VALUE;
            for (int i = 0; i < n; i++)
                if (!done[i] && at[i] <= time && pr[i] < minPR) { minPR = pr[i]; sel = i; }
            if (sel == -1) { time++; continue; }
            st[sel] = time; ft[sel] = time + bt[sel];
            tat[sel] = ft[sel] - at[sel]; wt[sel] = tat[sel] - bt[sel];
            addGantt(pid[sel], st[sel], ft[sel]);
            time = ft[sel]; done[sel] = true; order[idx++] = sel; count++;
        }
    }

    void doMLQ(int[] order, int q) {
        int[] q0 = new int[n], q1 = new int[n], q2 = new int[n];
        int c0 = 0, c1 = 0, c2 = 0;
        for (int i = 0; i < n; i++) {
            if      (pr[i] <= 2) q0[c0++] = i;
            else if (pr[i] <= 4) q1[c1++] = i;
            else                 q2[c2++] = i;
        }
        int idx = 0;
        int[] s0 = Arrays.copyOf(q0,c0), s1 = Arrays.copyOf(q1,c1), s2 = Arrays.copyOf(q2,c2);
        if (c0>0){doRRSubset(s0,q); for(int x:s0) order[idx++]=x;}
        if (c1>0){doRRSubset(s1,q); for(int x:s1) order[idx++]=x;}
        if (c2>0){doFCFSSubset(s2); for(int x:s2) order[idx++]=x;}
    }

    void doRRSubset(int[] sub, int q) {
        int[] rem=new int[n], stC=new int[n]; Arrays.fill(stC,-1);
        for(int i:sub) rem[i]=bt[i];
        int[] sorted=Arrays.copyOf(sub,sub.length); sortSubByArrival(sorted);
        Queue<Integer> ready=new LinkedList<>();
        int time=0,done=0,idx=0;
        while(idx<sorted.length&&at[sorted[idx]]<=time) ready.add(sorted[idx++]);
        while(done<sub.length){
            if(ready.isEmpty()){if(idx<sorted.length){time=at[sorted[idx]];ready.add(sorted[idx++]);}continue;}
            int i=ready.poll(); if(stC[i]==-1) stC[i]=time;
            int run=Math.min(q,rem[i]); addGantt(pid[i],time,time+run);
            time+=run; rem[i]-=run;
            while(idx<sorted.length&&at[sorted[idx]]<=time) ready.add(sorted[idx++]);
            if(rem[i]>0) ready.add(i);
            else{ft[i]=time;st[i]=stC[i];tat[i]=ft[i]-at[i];wt[i]=tat[i]-bt[i];done++;}
        }
    }

    void doFCFSSubset(int[] sub) {
        sortSubByArrival(sub); int time=0;
        for(int i:sub){st[i]=Math.max(time,at[i]);ft[i]=st[i]+bt[i];tat[i]=ft[i]-at[i];wt[i]=tat[i]-bt[i];addGantt(pid[i],st[i],ft[i]);time=ft[i];}
    }

    void doMLFQ(int[] order) {
        int[] quanta={4,8}, rem=Arrays.copyOf(bt,n), stC=new int[n]; Arrays.fill(stC,-1);
        int[] sorted=new int[n]; for(int i=0;i<n;i++) sorted[i]=i; sortSubByArrival(sorted);
        @SuppressWarnings("unchecked") Queue<Integer>[] qs=new Queue[3];
        for(int i=0;i<3;i++) qs[i]=new LinkedList<>();
        boolean[] fin=new boolean[n]; int time=0,done=0,idx=0;
        while(idx<n&&at[sorted[idx]]<=time) qs[0].add(sorted[idx++]);
        int maxI=n*60,iter=0;
        while(done<n&&iter++<maxI){
            int sel=-1,qi=-1;
            for(int i=0;i<3;i++){if(!qs[i].isEmpty()){sel=qs[i].poll();qi=i;break;}}
            if(sel==-1){if(idx<n){time=at[sorted[idx]];qs[0].add(sorted[idx++]);}continue;}
            if(stC[sel]==-1) stC[sel]=time;
            int run=(qi<2)?Math.min(quanta[qi],rem[sel]):rem[sel];
            addGantt(pid[sel],time,time+run); time+=run; rem[sel]-=run;
            while(idx<n&&at[sorted[idx]]<=time) qs[0].add(sorted[idx++]);
            if(rem[sel]>0) qs[Math.min(qi+1,2)].add(sel);
            else{ft[sel]=time;st[sel]=stC[sel];tat[sel]=ft[sel]-at[sel];wt[sel]=tat[sel]-bt[sel];fin[sel]=true;done++;}
        }
        Integer[] tmp=new Integer[n]; for(int i=0;i<n;i++) tmp[i]=i;
        Arrays.sort(tmp,Comparator.comparingInt(x->ft[x]));
        for(int i=0;i<n;i++) order[i]=tmp[i];
    }

    // ═════════════════════════════════════════
    //  LOAD BALANCING
    // ═════════════════════════════════════════
    void doLoadBalance(int[] order, int numCores, String strategy) {
        int[] cl = new int[numCores];
        for (int idx = 0; idx < n; idx++) {
            int i = order[idx], c = 0;
            if (strategy.equals("Round Robin")) {
                c = idx % numCores;
            } else if (strategy.equals("Least Loaded")) {
                for (int k = 1; k < numCores; k++) if (cl[k] < cl[c]) c = k;
            } else {
                c = -1;
                for (int k = 0; k < numCores; k++) if (cl[k] < 8) { c = k; break; }
                if (c == -1) { c = 0; for (int k = 1; k < numCores; k++) if (cl[k] < cl[c]) c = k; }
            }
            core[i] = c; cl[c] += bt[i];
        }
    }

    // ═════════════════════════════════════════
    //  HELPERS
    // ═════════════════════════════════════════
    void addGantt(String p, int s, int e) {
        gPid[gCount]=p; gStart[gCount]=s; gEnd[gCount]=e; gCount++;
    }

    void sortByArrival(int[] order) {
        Integer[] tmp = new Integer[n];
        for (int i=0;i<n;i++) tmp[i]=i;
        Arrays.sort(tmp, Comparator.comparingInt(x -> at[x]));
        for (int i=0;i<n;i++) order[i]=tmp[i];
    }

    void sortSubByArrival(int[] sub) {
        Integer[] tmp = new Integer[sub.length];
        for (int i=0;i<sub.length;i++) tmp[i]=sub[i];
        Arrays.sort(tmp, Comparator.comparingInt(x -> at[x]));
        for (int i=0;i<sub.length;i++) sub[i]=tmp[i];
    }

    String center(String s, int w) {
        if (s.length()>=w) return s.substring(0,w);
        int p=(w-s.length())/2;
        StringBuilder sb=new StringBuilder();
        for(int i=0;i<p;i++) sb.append(" ");
        sb.append(s);
        while(sb.length()<w) sb.append(" ");
        return sb.toString();
    }

    Label lbl(String t) {
        Label l = new Label(t);
        l.setFont(new Font("Arial", Font.PLAIN, 12));
        return l;
    }

    Button btn(String t, Color bg) {
        Button b = new Button(t);
        b.setBackground(bg); b.setForeground(Color.WHITE);
        b.setFont(new Font("Arial", Font.BOLD, 12));
        b.addActionListener(this);
        return b;
    }

    // ═════════════════════════════════════════
    //  MAIN
    // ═════════════════════════════════════════
    public static void main(String[] args) {
        Frame f = new Frame("CPU Load Balancing Simulator");
        CPULoadBalancer app = new CPULoadBalancer();
        app.init();
        f.add(app);
        f.setSize(960, 700);
        f.setVisible(true);
        f.addWindowListener(new WindowAdapter() {
            public void windowClosing(WindowEvent e) { System.exit(0); }
        });
    }

    interface Scrollable {}
}