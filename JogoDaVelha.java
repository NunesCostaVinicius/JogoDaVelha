/* -------------------------------------------------------
   PAINEL PRINCIPAL DO JOGO
--------------------------------------------------------- */

class JogoPainel extends JPanel implements ActionListener {

    JogoDaVelhaUltimate main;

    JButton[][] botoes = new JButton[3][3];
    JLabel status = new JLabel("", SwingConstants.CENTER);
    JLabel placarLabel = new JLabel("", SwingConstants.CENTER);

    JButton botaoReiniciar = new JButton("Reiniciar");
    JButton botaoVoltar = new JButton("Menu");
    JButton botaoTema = new JButton("Tema Claro");

    boolean temaEscuro = false;

    int modo;          // 1 = IA, 2 = PvP
    int dificuldade;   // -1 PvP, 0 easy, 1 medium, 2 hard(minimax)
    boolean turnoX = true;

    int placarX = 0, placarO = 0, empates = 0;

    public JogoPainel(JogoDaVelhaUltimate m, int modo, int dificuldade) {
        this.main = m;
        this.modo = modo;
        this.dificuldade = dificuldade;

        setLayout(new BorderLayout());

        // topo
        status.setFont(new Font("Arial", Font.BOLD, 20));
        placarLabel.setFont(new Font("Arial", Font.BOLD, 16));

        JPanel top = new JPanel(new GridLayout(2,1));
        top.add(status);
        top.add(placarLabel);
        add(top, BorderLayout.NORTH);

        // tabuleiro
        JPanel centro = new JPanel(new GridLayout(3,3));
        Font f = new Font("Arial", Font.BOLD, 50);
        for(int i=0;i<3;i++){
            for(int j=0;j<3;j++){
                botoes[i][j] = new JButton("");
                botoes[i][j].setFont(f);
                botoes[i][j].addActionListener(this);
                botoes[i][j].setFocusPainted(false);
                centro.add(botoes[i][j]);
            }
        }
        add(centro, BorderLayout.CENTER);

        // rodapé
        JPanel baixo = new JPanel();
        botaoReiniciar.addActionListener(e -> reiniciar());
        botaoVoltar.addActionListener(e -> main.voltarMenu());
        botaoTema.addActionListener(e -> trocarTema());
        baixo.add(botaoReiniciar);
        baixo.add(botaoVoltar);
        baixo.add(botaoTema);

        add(baixo, BorderLayout.SOUTH);

        carregarEstatisticas();
        atualizarPlacar();
        atualizarStatus();

        aplicarTema();
    }

    /* ---------------- Tema ---------------- */

    void aplicarTema(){
        Color bg = temaEscuro ? new Color(40,40,40):Color.WHITE;
        Color fg = temaEscuro ? Color.WHITE:Color.BLACK;

        setBackground(bg);
        status.setForeground(fg);
        placarLabel.setForeground(fg);

        for(int i=0;i<3;i++)
            for(int j=0;j<3;j++){
                botoes[i][j].setBackground(temaEscuro?new Color(70,70,70):Color.LIGHT_GRAY);
                botoes[i][j].setForeground(fg);
            }
    }

    void trocarTema(){
        temaEscuro = !temaEscuro;
        botaoTema.setText(temaEscuro?"Tema Escuro":"Tema Claro");
        aplicarTema();
    }

    /* ---------------- Sons ---------------- */

    void som(float f, int ms){
        try{
            byte[] buf=new byte[1];
            AudioFormat af=new AudioFormat(8000f,8,1,true,false);
            SourceDataLine sdl=AudioSystem.getSourceDataLine(af);
            sdl.open(af); sdl.start();
            for(int i=0;i<ms*8;i++){
                double ang=i/(8000f/f)*2*Math.PI;
                buf[0]=(byte)(Math.sin(ang)*100);
                sdl.write(buf,0,1);
            }
            sdl.drain();sdl.stop();sdl.close();
        }catch(Exception e){}
    }

    void somClique(){ som(500,50); }
    void somVitoria(){ som(900,100); }
    void somEmpate(){ som(300,120); }

    /* ---------------- Animação ---------------- */

    void animar(JButton b){
        Color old=b.getBackground();
        b.setBackground(Color.YELLOW);
        new Timer(150, e->b.setBackground(old)).start();
    }

    /* ---------------- Estatísticas ---------------- */

    void salvarEstatisticas(){
        try(PrintWriter pw=new PrintWriter("estatisticas.txt")){
            pw.println(placarX);
            pw.println(placarO);
            pw.println(empates);
        } catch(Exception e){}
    }

    void carregarEstatisticas(){
        try(BufferedReader br=new BufferedReader(new FileReader("estatisticas.txt"))){
            placarX=Integer.parseInt(br.readLine());
            placarO=Integer.parseInt(br.readLine());
            empates=Integer.parseInt(br.readLine());
        } catch(Exception e){}
    }

    /* ---------------- Lógica de Jogo ---------------- */

    void atualizarPlacar(){
        placarLabel.setText("X: "+placarX+"  |  O: "+placarO+"  |  Empates: "+empates);
    }

    void atualizarStatus(){
        if(modo==2) status.setText(turnoX?"Vez do X":"Vez do O");
        else status.setText(turnoX?"Sua vez (X)":"IA pensando...");
    }

    @Override
    public void actionPerformed(ActionEvent e){
        JButton b=(JButton)e.getSource();
        if(!b.getText().equals("")) return;

        if(modo==2) jogadaPvP(b);
        else jogadaPlayerVsIA(b);
    }

    /* ---------------- PvP ---------------- */

    void jogadaPvP(JButton b){
        b.setText(turnoX?"X":"O");
        somClique();
        animar(b);

        if(verifica(turnoX?"X":"O")){
            status.setText((turnoX?"X":"O")+" venceu!");
            if(turnoX) placarX++; else placarO++;
            atualizarPlacar(); salvarEstatisticas();
            somVitoria();
            bloquear();
            return;
        }
        if(cheio()){
            empate();
            return;
        }

        turnoX=!turnoX;
        atualizarStatus();
    }

    /* ---------------- IA ---------------- */

    void jogadaPlayerVsIA(JButton b){
        if(!turnoX) return;

        b.setText("X");
        somClique();
        animar(b);

        if(verifica("X")){
            status.setText("Você venceu!");
            placarX++; atualizarPlacar(); salvarEstatisticas();
            somVitoria();
            bloquear(); return;
        }
        if(cheio()){ empate(); return; }

        turnoX=false;
        status.setText("IA pensando...");

        new Timer(500, e->{((Timer)e.getSource()).stop(); jogadaIA();}).start();
    }

    void jogadaIA(){
        int[] m = (dificuldade==0)? jogadaAleatoria():
                   (dificuldade==1)? jogadaMedia():
                                     minimaxJogada();
        JButton b=botoes[m[0]][m[1]];
        b.setText("O"); b.setForeground(Color.RED);
        somClique(); animar(b);

        if(verifica("O")){
            status.setText("IA venceu!");
            placarO++; atualizarPlacar(); salvarEstatisticas();
            somVitoria();
            bloquear(); return;
        }
        if(cheio()){ empate(); return; }

        turnoX=true;
        atualizarStatus();
    }

    /* ---------------- IA: Fácil ---------------- */

    int[] jogadaAleatoria(){
        while(true){
            int i=(int)(Math.random()*3);
            int j=(int)(Math.random()*3);
            if(botoes[i][j].getText().equals("")) return new int[]{i,j};
        }
    }

    /* ---------------- IA: Média ---------------- */
    int[] jogadaMedia(){
        // 50% minimax, 50% aleatório
        return Math.random()<0.5? jogadaAleatoria(): minimaxJogada();
    }

    /* ---------------- IA: Difícil (Minimax) ---------------- */

    int[] minimaxJogada(){
        int best=-999;
        int[] move={0,0};

        for(int i=0;i<3;i++)
            for(int j=0;j<3;j++)
                if(botoes[i][j].getText().equals("")){
                    botoes[i][j].setText("O");
                    int score=minimax(false);
                    botoes[i][j].setText("");

                    if(score>best){
                        best=score; move=new int[]{i,j};
                    }
                }
        return move;
    }

    int minimax(boolean max){
        if(verifica("O")) return 1;
        if(verifica("X")) return -1;
        if(cheio()) return 0;

        int best=max?-999:999;

        for(int i=0;i<3;i++)
            for(int j=0;j<3;j++)
                if(botoes[i][j].getText().equals("")){
                    botoes[i][j].setText(max?"O":"X");
                    int score=minimax(!max);
                    botoes[i][j].setText("");

                    if(max) best=Math.max(best,score);
                    else best=Math.min(best,score);
                }
        return best;
    }

    /* ---------------- Utilidades ---------------- */

    boolean verifica(String p){
        for(int i=0;i<3;i++)
            if(botoes[i][0].getText().equals(p) &&
               botoes[i][1].getText().equals(p) &&
               botoes[i][2].getText().equals(p))
               return true;

        for(int j=0;j<3;j++)
            if(botoes[0][j].getText().equals(p) &&
               botoes[1][j].getText().equals(p) &&
               botoes[2][j].getText().equals(p))
               return true;

        if(botoes[0][0].getText().equals(p) &&
           botoes[1][1].getText().equals(p) &&
           botoes[2][2].getText().equals(p))
           return true;

        if(botoes[0][2].getText().equals(p) &&
           botoes[1][1].getText().equals(p) &&
           botoes[2][0].getText().equals(p))
           return true;

        return false;
    }

    boolean cheio(){
        for(int i=0;i<3;i++)
            for(int j=0;j<3;j++)
                if(botoes[i][j].getText().equals(""))
                    return false;
        return true;
    }

    void bloquear(){
        for(int i=0;i<3;i++)
            for(int j=0;j<3;j++)
                botoes[i][j].setEnabled(false);
    }

    void desbloquear(){
        for(int i=0;i<3;i++)
            for(int j=0;j<3;j++)
                botoes[i][j].setEnabled(true);
    }

    void empate(){
        status.setText("Empate!");
        empates++; atualizarPlacar(); salvarEstatisticas();
        somEmpate();
        bloquear();
    }

    void reiniciar(){
        for(int i=0;i<3;i++)
            for(int j=0;j<3;j++){
                botoes[i][j].setText("");
                botoes[i][j].setEnabled(true);
            }
        turnoX=true;
        atualizarStatus();
        aplicarTema();
    }
}
