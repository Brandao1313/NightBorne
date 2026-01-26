import javax.swing.JFrame;
import java.awt.Canvas;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Rectangle;
import java.awt.event.KeyEvent;
import java.awt.event.KeyListener;
import java.awt.image.BufferStrategy;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import javax.imageio.ImageIO;
import java.util.Random; 
import javax.sound.sampled.AudioInputStream;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.Clip;
import java.io.File;
import java.net.URL;

public class Game extends Canvas implements Runnable, KeyListener {

    public static JFrame frame;
    private boolean isRunning = true;
    public boolean isPaused = false;
    
    // Debug desligado para o jogo final
    public boolean debugMode = false; 
    
    private final int WIDTH = 320;  
    private final int HEIGHT = 180; 
    private final int SCALE = 5;    

    // IMAGENS
    private BufferedImage[] heroIdle, heroRun, heroAttack, heroJump, heroFall, heroHit, heroDeath;
    private BufferedImage[] currentAnim; 
    private BufferedImage[] enemyIdle, mageIdle, skeletonWalk, batFly; 
    private BufferedImage bossImage; 
    // CENÁRIOS: 1=Floresta, 2=Castelo, 3=Boss Arena
    private BufferedImage background1, background2, background3, menuImage; 
    public BufferedImage previewChar; 

    public Sound backgroundMusic;
    public Sound attackSound;

    // MENU
    public String gameState = "MENU"; 
    public String[] menuOptions = {"JOGAR", "PERSONAGENS", "CRÉDITOS", "SAIR"}; 
    public int currentOption = 0;
    public int charSelecionado = 0; 
    public String[] nomesChar = {"ASSASSINO", "CAVALEIRO", "GUERREIRA"};

    public ArrayList<Rectangle> plataformas = new ArrayList<>();

    // JOGADOR
    public int x = 100, y = 500; 
    public int speed = 5;
    public double vspd = 0, gravity = 0.4;
    public int jumpSpeed = -12; 
    public boolean isJumping = false;
    public int dir = 1;
    public boolean right, left, jump, attack; 
    public boolean attackPressed = false;
    
    public boolean isJumpAttacking = false; 
    public boolean isAttacking = false;
    public int shockwaveFrames = 0; 
    public Rectangle shockwaveBox = null; 

    public int maxLife = 100;
    public int life = 100;
    public boolean isDamaged = false; 
    public int damageFrames = 0; 
    public boolean isDead = false;

    public int nivel = 1; 
    public int showMessageTime = 0;

    public ArrayList<Inimigo> inimigos = new ArrayList<>();
    public ArrayList<Rectangle> fireballs = new ArrayList<Rectangle>();
    public ArrayList<Integer> fireballsDir = new ArrayList<Integer>();

    public int frames = 0, index = 0;
    public boolean isMoving = false; 
    public Random rand = new Random(); 

    // --- CONFIGURAÇÃO DE CHÃO ---
    public final int CHAO_FASE_1 = 680; // Floresta
    public final int CHAO_FASE_2 = 800; // Castelo
    public final int CHAO_BOSS = 750;   // Arena Boss (Ajustado)

    public int getAlturaTerreno(int xAtual) {
        // FASE 4 (BOSS)
        if (nivel == 4) return CHAO_BOSS;
        
        // FASES 2 e 3 (CASTELO)
        if (nivel >= 2) return CHAO_FASE_2; 

        // FASE 1 (FLORESTA COM CURVAS)
        int baseHeight = 0;
        if(xAtual < 420) baseHeight = 610; 
        else if(xAtual < 800) baseHeight = 610 - (int)((xAtual - 420) * 0.20); 
        else if(xAtual < 1100) {
            int alturaNoMeio = 610 - (int)((800 - 420) * 0.20); 
            return (alturaNoMeio - (int)((xAtual - 800) * 0.16)) + 80;
        }
        else baseHeight = 485;
        
        return baseHeight + 80;
    }

    // --- SOM ---
    public class Sound {
        private Clip clip;
        public Sound(String name) {
            try {
                // Tenta carregar do classpath
                URL url = getClass().getResource("/assets" + name);
                
                // Se falhar, tenta carregar do arquivo direto
                if (url == null) {
                    File file = new File("assets" + name);
                    if (file.exists()) url = file.toURI().toURL();
                }

                if (url != null) {
                    AudioInputStream ais = AudioSystem.getAudioInputStream(url);
                    clip = AudioSystem.getClip();
                    clip.open(ais);
                }
            } catch (Exception e) {}
        }
        public void play() { try { if(clip!=null) { if(clip.isRunning()) clip.stop(); clip.setFramePosition(0); clip.start(); } } catch(Exception e){} }
        public void loop() { try { if(clip!=null) clip.loop(Clip.LOOP_CONTINUOUSLY); } catch(Exception e){} }
    }

    public class Inimigo {
        public int x, y, startY, tipo, vida, maxVida;
        public int cooldown = 0, frame = 0, index = 0;
        public double vspd = 0, velocidade = 1; 
        public Inimigo(int x, int y, int tipo) {
            this.x = x; this.y = y; this.tipo = tipo;
            // Balanceamento
            if(tipo == 1) { this.maxVida = 50; this.velocidade = 1.0 + rand.nextDouble(); } // Orc
            else if(tipo == 2) { this.maxVida = 30; this.velocidade = 0; } // Mago
            else if(tipo == 3) { this.maxVida = 70; this.velocidade = 1.5 + rand.nextDouble(); } // Esqueleto
            else if(tipo == 4) { this.maxVida = 20; this.velocidade = 3.5 + rand.nextDouble(); } // Morcego
            else if(tipo == 99) { this.maxVida = 1500; this.velocidade = 0.8; } // BOSS
            
            this.vida = this.maxVida;
            if(tipo != 99) this.velocidade += rand.nextDouble(); 
        }
    }

    public Game() {
        System.out.println("--- NIGHTBORNE FINAL ---");
        this.addKeyListener(this);
        this.setPreferredSize(new Dimension(WIDTH * SCALE, HEIGHT * SCALE));
        initFrame();
        
        try {
            try { Spritesheet enemySheet = new Spritesheet("/assets/inimigo.png"); enemyIdle = new BufferedImage[4]; for(int i=0; i<4; i++) enemyIdle[i] = safeSprite(enemySheet, i*100, 0, 100, 100); } catch (Exception e) {}
            try { Spritesheet mageSheet = new Spritesheet("/assets/mago.png"); mageIdle = new BufferedImage[8]; for(int i=0; i<8; i++) mageIdle[i] = safeSprite(mageSheet, i*150, 0, 150, 150); } catch (Exception e) {}
            try { Spritesheet skelSheet = new Spritesheet("/assets/esqueleto.png"); skeletonWalk = new BufferedImage[4]; int wSkel = (skelSheet.getHeight() < 100) ? 64 : 150; for(int i=0; i<4; i++) skeletonWalk[i] = safeSprite(skelSheet, i*wSkel, 0, wSkel, skelSheet.getHeight()); } catch (Exception e) {}
            try { Spritesheet batSheet = new Spritesheet("/assets/bat.png"); batFly = new BufferedImage[4]; int wBat = (batSheet.getHeight() > 40) ? 64 : 32; for(int i=0; i<4; i++) batFly[i] = safeSprite(batSheet, i*wBat, 0, wBat, batSheet.getHeight()); } catch (Exception e) {}
            
            // BOSS
            try { 
                URL bossUrl = getClass().getResource("/assets/boss.png"); 
                if(bossUrl == null) bossUrl = new File("assets/boss.png").toURI().toURL(); 
                bossImage = ImageIO.read(bossUrl); 
            } catch (Exception e) {}

            // BACKGROUNDS
            try { background1 = ImageIO.read(getClass().getResource("/assets/Background1.png")); } catch (Exception e) {} 
            if(background1 == null) try { background1 = ImageIO.read(getClass().getResource("/assets/Background.png")); } catch (Exception e) {}
            
            try { background2 = ImageIO.read(getClass().getResource("/assets/Background2.png")); } catch (Exception e) {}
            
            // --- CARREGA BACKGROUND DO BOSS COM SEGURANÇA ---
            try {
                // Tenta nome exato
                background3 = ImageIO.read(getClass().getResource("/assets/Background3.png"));
            } catch(Exception e) {}

            if(background3 == null) {
                try {
                    // Tenta minúsculo
                    background3 = ImageIO.read(getClass().getResource("/assets/background3.png"));
                } catch(Exception e) {}
            }

            if(background3 == null) {
                try {
                    // Tenta direto no arquivo
                    background3 = ImageIO.read(new File("assets/Background3.png"));
                } catch(Exception e) {}
            }

            if(background3 == null) {
                System.out.println("⚠️ AVISO: Background3.png não encontrado. Usando Background2.");
                background3 = background2; 
            } else {
                System.out.println("✅ Background3 Carregado!");
            }

            try { menuImage = ImageIO.read(getClass().getResource("/assets/Menu.png")); } catch (Exception e) {}

            backgroundMusic = new Sound("/music.wav"); 
            attackSound = new Sound("/attack.wav");
            if(backgroundMusic != null) backgroundMusic.loop();

        } catch (Exception e) { System.out.println("Erro: " + e); }

        plataformas.add(new Rectangle(220, 460 + 80, 200, 20)); 
        plataformas.add(new Rectangle(850, 340 + 80, 300, 20)); 
        plataformas.add(new Rectangle(1200, 490 + 80, 200, 20)); 
        
        carregarPersonagem(); 
        iniciarNivel(1);
    }

    public void carregarPersonagem() {
        String charBase = "hero"; 
        int fIdle=8, fRun=8, fAttack=4, fJump=2, fFall=2, fHit=3, fDeath=8;

        if (charSelecionado == 0) { charBase = "hero"; } 
        else if (charSelecionado == 1) { charBase = "hero2"; fIdle=4; fRun=6; fAttack=4; fDeath=6; } 
        else if (charSelecionado == 2) { charBase = "hero3"; }

        heroIdle = carregarAnimacaoHibrido(charBase, "idle", fIdle);
        heroRun = carregarAnimacaoHibrido(charBase, "run", fRun);
        
        heroAttack = carregarAnimacaoHibrido(charBase, "attack", fAttack); 
        if(heroAttack == null) heroAttack = carregarAnimacaoHibrido(charBase, "atta", fAttack);

        heroJump = carregarAnimacaoHibrido(charBase, "jump", fJump);
        heroFall = carregarAnimacaoHibrido(charBase, "fall", fFall);
        heroHit = carregarAnimacaoHibrido(charBase, "hit", fHit);
        heroDeath = carregarAnimacaoHibrido(charBase, "death", fDeath);

        currentAnim = heroIdle;
        if(heroIdle != null && heroIdle.length > 0) previewChar = heroIdle[0];
        else {
             previewChar = new BufferedImage(100,100,BufferedImage.TYPE_INT_RGB);
             Graphics g = previewChar.getGraphics(); g.setColor(Color.MAGENTA); g.fillRect(0,0,100,100); g.dispose();
             heroIdle = new BufferedImage[]{previewChar}; heroRun = heroIdle; heroAttack = heroIdle;
        }
    }

    public BufferedImage[] carregarAnimacaoHibrido(String nomeBase, String tipo, int frames) {
        String pathPasta = "/assets/" + tipo + "/" + nomeBase + "_" + tipo + ".png";
        BufferedImage[] anim = carregarAnimacaoManual(pathPasta, frames);
        if(anim != null) return anim;
        String pathRaiz = "/assets/" + nomeBase + "_" + tipo + ".png";
        return carregarAnimacaoManual(pathRaiz, frames);
    }

    public BufferedImage[] carregarAnimacaoManual(String path, int frames) {
        try {
            URL url = getClass().getResource(path);
            if(url == null) { File f = new File("." + path); if(f.exists()) url = f.toURI().toURL(); else return null; } 
            
            BufferedImage img = ImageIO.read(url);
            int h = img.getHeight(); 
            int w = img.getWidth();
            int frameWidth = w / frames;
            
            BufferedImage[] anim = new BufferedImage[frames];
            for(int i=0; i<frames; i++) {
                BufferedImage cleanFrame = new BufferedImage(frameWidth, h, BufferedImage.TYPE_INT_ARGB);
                Graphics g = cleanFrame.getGraphics();
                g.drawImage(img.getSubimage(i*frameWidth, 0, frameWidth, h), 0, 0, null);
                g.dispose();
                anim[i] = cleanFrame;
            }
            return anim;
        } catch (Exception e) { return null; }
    }

    public BufferedImage safeSprite(Spritesheet sheet, int x, int y, int w, int h) {
        try {
            if (sheet == null || sheet.getWidth() == 0) return null;
            BufferedImage cleanFrame = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
            Graphics g = cleanFrame.getGraphics();
            g.drawImage(sheet.getSprite(x, y, w, h), 0, 0, null);
            g.dispose();
            return cleanFrame;
        } catch (Exception e) { return null; }
    }

    public void initFrame() {
        frame = new JFrame("NightBorne");
        frame.add(this);
        frame.setResizable(false);
        frame.pack();
        frame.setLocationRelativeTo(null);
        frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        frame.setVisible(true);
    }

    public synchronized void start() { new Thread(this).start(); }
    
    public void run() {
        this.requestFocus();
        long lastTime = System.nanoTime();
        double amountOfTicks = 60.0;
        double ns = 1000000000 / amountOfTicks;
        double delta = 0;
        while (isRunning) {
            long now = System.nanoTime();
            delta += (now - lastTime) / ns;
            lastTime = now;
            if (delta >= 1) { tick(); render(); delta--; }
        }
    }

    public void iniciarNivel(int n) {
        nivel = n;
        inimigos.clear(); fireballs.clear(); fireballsDir.clear();
        x = 100; vspd = 0; isDead = false;
        
        y = getAlturaTerreno(x) - 100; 
        
        isJumpAttacking = false; isAttacking = false;
        currentAnim = heroIdle; 
        
        // RECUPERA VIDA NA TROCA DE FASE
        life = 100;

        if(n == 1) { // Fase 1
            inimigos.add(new Inimigo(800, 600 + 80, 3)); 
            inimigos.add(new Inimigo(1300, 500 + 80, 3)); 
        }
        else if(n == 2) { // Fase 2
            int chao = CHAO_FASE_2; 
            inimigos.add(new Inimigo(600, chao, 4)); 
            inimigos.add(new Inimigo(1000, chao, 1)); 
        }
        else if(n == 3) { // Fase 3
            int chao = CHAO_FASE_2;
            inimigos.add(new Inimigo(500, chao, 2)); 
            inimigos.add(new Inimigo(900, chao, 3)); 
            inimigos.add(new Inimigo(1400, chao, 3));
        }
        else if(n == 4) { // Fase 4: O BOSS
             int chaoBoss = CHAO_BOSS;
             inimigos.add(new Inimigo(1100, chaoBoss, 99)); 
        }
    }

    public void tick() {
        if(gameState.equals("MENU") || gameState.equals("CREDITS") || gameState.equals("CHAR_SELECT")) return;
        if(isPaused) return;

        if(life <= 0) {
            if(!isDead) { isDead = true; index = 0; frames = 0; currentAnim = heroDeath; }
            if(currentAnim != null) {
                frames++;
                if(frames > 10) { frames = 0; if(index < currentAnim.length - 1) index++; }
            }
            return;
        }

        // INVENCIBILIDADE (1 SEGUNDO)
        if(isDamaged) { 
            damageFrames++; 
            if(damageFrames == 60) { isDamaged = false; damageFrames = 0; } 
        }

        if(attack && !attackPressed) {
            attackPressed = true; 
            if(!isAttacking) {
                isAttacking = true;
                currentAnim = heroAttack;
                index = 0; frames = 0;
                if(attackSound != null) attackSound.play();
            }
        }

        isMoving = false; 
        if(right) { x += speed; dir = 1; isMoving = true; } 
        else if(left) { x -= speed; dir = -1; isMoving = true; }

        if(jump) { if(!isJumping) { vspd = jumpSpeed; isJumping = true; } }
        y += vspd; 
        vspd += gravity;

        int alturaChaoAtual = getAlturaTerreno(x);
        boolean emPlataforma = false;
        if(vspd >= 0) { 
            for(Rectangle plat : plataformas) {
                if(x + 40 > plat.x && x < plat.x + plat.width && y + 80 >= plat.y && y + 80 <= plat.y + 25) {
                    y = plat.y - 80; vspd = 0; isJumping = false; emPlataforma = true;
                }
            }
        }

        if(!emPlataforma) {
            if(y >= alturaChaoAtual) { y = alturaChaoAtual; vspd = 0; isJumping = false; }
        }
        
        if(isAttacking && currentAnim != null && index >= 0 && index <= 3) {
            checarAtaqueNormalEmTodos();
        }

        frames++; 
        int maxFramesAnim = 1;
        
        if(isAttacking) {
            currentAnim = heroAttack;
            maxFramesAnim = (currentAnim != null) ? currentAnim.length : 1;
            if(frames > 5) { 
                frames = 0; index++;
                if(index >= maxFramesAnim) { index = 0; isAttacking = false; }
            }
        } 
        else if(isJumping) {
            if(vspd < 0 && heroJump != null) currentAnim = heroJump;
            else if(vspd > 0 && heroFall != null) currentAnim = heroFall;
            else if(heroIdle != null) currentAnim = heroIdle;
            maxFramesAnim = (currentAnim != null) ? currentAnim.length : 1;
            if(frames > 10) { frames = 0; index++; if(index >= maxFramesAnim) index=0; }
        } 
        else if(isMoving) {
            currentAnim = heroRun; 
            maxFramesAnim = (currentAnim != null) ? currentAnim.length : 1;
            if(frames > 5) { 
                frames = 0; index++; 
                if(index >= maxFramesAnim) index = 0; 
            }
        } 
        else {
            currentAnim = heroIdle;
            maxFramesAnim = (currentAnim != null) ? currentAnim.length : 1;
            if(frames > 10) { frames = 0; index++; if(index >= maxFramesAnim) index = 0; }
        }
        
        if(currentAnim == null) currentAnim = heroIdle; 

        for(int i = 0; i < inimigos.size(); i++) {
            Inimigo en = inimigos.get(i); 
            
            if(en.tipo == 1 || en.tipo == 3 || en.tipo == 99) { 
                if(x < en.x) en.x -= en.velocidade; else if(x > en.x) en.x += en.velocidade;
                en.y += en.vspd; en.vspd += gravity;
                int chaoInimigo = getAlturaTerreno(en.x);
                if(en.y >= chaoInimigo) { en.y = chaoInimigo; en.vspd = 0; }
                
                int damage = (en.tipo == 99) ? 25 : 10;
                int hitboxW = (en.tipo == 99) ? 200 : 60;
                checarDanoNoPlayer(new Rectangle(en.x+40, en.y-60, hitboxW, 80), damage); 
            }
            else if(en.tipo == 2) { 
                en.y = getAlturaTerreno(en.x); en.cooldown++;
                if(en.cooldown > 150) { en.cooldown = 0; fireballs.add(new Rectangle(en.x + 20, en.y - 50, 30, 30)); fireballsDir.add(x < en.x ? -1 : 1); }
                checarDanoNoPlayer(new Rectangle(en.x+50, en.y-60, 60, 80), 10);
            }
            else if(en.tipo == 4) { 
                if(x < en.x) en.x -= en.velocidade; else if(x > en.x) en.x += en.velocidade;
                if((y - 80) < en.y) en.y -= 2; else if((y - 80) > en.y) en.y += 2; 
                checarDanoNoPlayer(new Rectangle(en.x, en.y, 60, 60), 5);
            }

            if(en.tipo != 99) {
                en.frame++; 
                if(en.frame > 10) { en.frame = 0; en.index++; if(en.index >= 3) en.index = 0; }
            }
        }

        if(inimigos.isEmpty()) { 
            showMessageTime++; 
            if(showMessageTime > 100) { 
                showMessageTime = 0; 
                if(nivel < 4) iniciarNivel(nivel + 1); 
                else if(nivel == 4) { life = 100; nivel = 5; } // Vitória
            } 
        }

        for(int i = 0; i < fireballs.size(); i++) {
            Rectangle tiro = fireballs.get(i); tiro.x += (7 * fireballsDir.get(i));
            if(tiro.x < -100 || tiro.x > 1500) { fireballs.remove(i); fireballsDir.remove(i); i--; } else { checarDanoNoPlayer(tiro, 15); }
        }
    }

    public void checarDanoNoPlayer(Rectangle hitboxInimigo, int dano) {
        if(isDamaged || life <= 0) return; 
        Rectangle playerBox = new Rectangle(x + 100, y - 60, 60, 80); 
        if(playerBox.intersects(hitboxInimigo)) { 
            life -= dano; 
            isDamaged = true; 
            if(heroHit != null) { currentAnim = heroHit; index = 0; frames = 0; }
        }
    }

    public void checarAtaqueNormalEmTodos() {
        int range = 200;
        Rectangle ataqueBox = new Rectangle(x + (dir == 1 ? 50 : -170), y - 100, range, 150); 
        if(debugMode) { shockwaveBox = ataqueBox; shockwaveFrames = 5; }
        aplicarDano(ataqueBox, 25); 
    }

    public void aplicarDano(Rectangle areaDeDano, int dano) {
        for(int i = 0; i < inimigos.size(); i++) {
            Inimigo en = inimigos.get(i); 
            Rectangle inimigoBox;
            if(en.tipo == 99) inimigoBox = new Rectangle(en.x + 100, en.y - 400, 400, 400); 
            else inimigoBox = new Rectangle(en.x + 40, en.y - 60, 80, 100); 

            if(areaDeDano.intersects(inimigoBox)) { 
                en.vida -= dano; 
                if(en.tipo != 99) { if(x < en.x) en.x += 30; else en.x -= 30; }
                else { if(x < en.x) en.x += 5; else en.x -= 5; }

                if(en.vida <= 0) { inimigos.remove(i); i--; } 
            }
        }
    }

    public void render() {
        BufferStrategy bs = this.getBufferStrategy();
        if (bs == null) { this.createBufferStrategy(3); return; }
        Graphics g = bs.getDrawGraphics();
        g.setColor(new Color(10, 10, 20)); g.fillRect(0, 0, WIDTH * SCALE, HEIGHT * SCALE);

        if(gameState.equals("MENU")) {
            if(menuImage != null) g.drawImage(menuImage, 0, 0, WIDTH * SCALE, HEIGHT * SCALE, null);
            else { g.setColor(new Color(50, 20, 20)); g.fillRect(0, 0, WIDTH*SCALE, HEIGHT*SCALE); }
            g.setFont(new Font("Arial", Font.BOLD, 30));
            int[] yPos = {330, 390, 450, 510}; 
            for(int i = 0; i < menuOptions.length; i++) {
                if(i == currentOption) {
                    g.setColor(Color.YELLOW);
                    String texto = menuOptions[i];
                    if(i == 0) texto = "> " + texto + " <"; else texto = "> " + texto;
                    drawCenteredString(g, texto, WIDTH * SCALE, yPos[i]);
                }
            }
        }
        else if(gameState.equals("CREDITS")) {
            g.setColor(Color.BLACK); g.fillRect(0,0,WIDTH*SCALE, HEIGHT*SCALE);
            g.setColor(Color.WHITE); g.setFont(new Font("Arial", Font.BOLD, 30)); g.drawString("CRÉDITOS", 100, 100);
            g.setFont(new Font("Arial", Font.PLAIN, 25)); g.setColor(Color.CYAN); g.drawString("Desenvolvido por:", 100, 150);
            g.setColor(Color.WHITE); g.drawString("Anderson Brandao", 100, 200); g.drawString("Fernanda Vogado", 100, 240);
            g.setColor(Color.YELLOW); g.setFont(new Font("Arial", Font.BOLD, 20)); g.drawString("Pressione ENTER para voltar", 100, 400);
        }
        else if(gameState.equals("CHAR_SELECT")) {
            g.setColor(Color.BLACK); g.fillRect(0,0,WIDTH*SCALE, HEIGHT*SCALE);
            g.setColor(Color.WHITE); g.setFont(new Font("Arial", Font.BOLD, 30)); 
            drawCenteredString(g, "ESCOLHA SEU HERÓI", WIDTH * SCALE, 100);
            if(previewChar != null) g.drawImage(previewChar, WIDTH*SCALE/2 - 150, 120, 300, 300, null);
            else { g.setColor(Color.RED); g.drawRect(WIDTH*SCALE/2 - 50, 250, 100, 100); }
            g.setFont(new Font("Arial", Font.BOLD, 40)); g.setColor(Color.YELLOW);
            drawCenteredString(g, "< " + nomesChar[charSelecionado] + " >", WIDTH*SCALE, 480);
            g.setFont(new Font("Arial", Font.PLAIN, 20)); g.setColor(Color.WHITE);
            drawCenteredString(g, "Pressione ENTER para confirmar", WIDTH*SCALE, 530);
        }
        else if(gameState.equals("GAME")) {
            // LÓGICA DE CENÁRIOS
            if(nivel == 1) {
                if(background1 != null) g.drawImage(background1, 0, 0, WIDTH * SCALE, HEIGHT * SCALE, null);
            } else if(nivel == 2 || nivel == 3) {
                if(background2 != null) g.drawImage(background2, 0, 0, WIDTH * SCALE, HEIGHT * SCALE, null);
            } else if(nivel == 4) { // BOSS
                if(background3 != null) g.drawImage(background3, 0, 0, WIDTH * SCALE, HEIGHT * SCALE, null);
                else if(background2 != null) g.drawImage(background2, 0, 0, WIDTH * SCALE, HEIGHT * SCALE, null);
            } else { // VITÓRIA
                g.setColor(Color.BLACK); g.fillRect(0,0,WIDTH*SCALE, HEIGHT*SCALE);
                g.setColor(Color.YELLOW); g.setFont(new Font("Arial", Font.BOLD, 50)); 
                drawCenteredString(g, "VITÓRIA LENDÁRIA!", WIDTH*SCALE, HEIGHT*SCALE/2);
                g.setFont(new Font("Arial", Font.PLAIN, 20)); g.setColor(Color.WHITE);
                drawCenteredString(g, "Pressione Enter para reiniciar", WIDTH*SCALE, HEIGHT*SCALE/2 + 60);
            }

            if(nivel <= 4) {
                Inimigo bossAtual = null;
                for(Inimigo en : inimigos) {
                    BufferedImage sprite = null; int drawX = en.x, drawY = en.y; 
                    int width = 300, height = 300; 
                    int offY = 220; 

                    if(en.tipo == 1) { if(enemyIdle != null) sprite = enemyIdle[en.index]; drawY -= offY; } 
                    else if(en.tipo == 2) { if(mageIdle != null) sprite = mageIdle[en.index]; drawY -= 240; } 
                    else if(en.tipo == 3) { if(skeletonWalk != null) sprite = skeletonWalk[en.index]; drawY -= 200; } 
                    else if(en.tipo == 4) { if(batFly != null) sprite = batFly[en.index]; drawY -= 150; width=250; height=250; } 
                    else if(en.tipo == 99) { 
                        bossAtual = en;
                        if(bossImage != null) sprite = bossImage; 
                        width = 600; height = 600; drawY -= 480; 
                    }

                    if(sprite != null) { 
                        if(x < en.x) g.drawImage(sprite, drawX, drawY, width, height, null); 
                        else g.drawImage(sprite, drawX + width, drawY, -width, height, null); 
                    } 
                }

                g.setColor(Color.ORANGE); for(Rectangle tiro : fireballs) g.fillOval(tiro.x, tiro.y, tiro.width, tiro.height);

                BufferedImage spriteDraw = null;
                if(currentAnim != null && index < currentAnim.length) { spriteDraw = currentAnim[index]; }
                
                if(spriteDraw != null) { 
                    int wChar = 300; int hChar = 300; 
                    int offY = 185; int offX = 130; 
                    if(isDamaged && damageFrames % 10 < 5) { } else {
                        if(dir == 1) g.drawImage(spriteDraw, x - offX, y - offY, wChar, hChar, null); 
                        else g.drawImage(spriteDraw, x + offX + 40, y - offY, -wChar, hChar, null); 
                    }
                } 
                else { g.setColor(Color.RED); g.fillRect(x, y-60, 60, 80); }

                if(debugMode) {
                   if(shockwaveBox != null && shockwaveFrames > 0) {
                       g.setColor(new Color(255,0,0,100));
                       g.fillRect(shockwaveBox.x, shockwaveBox.y, shockwaveBox.width, shockwaveBox.height);
                       shockwaveFrames--;
                   }
                }

                // HUD JOGADOR
                if(life > 0) {
                    g.setColor(Color.BLACK); g.fillRect(18, 18, 204, 24); g.setColor(Color.RED); g.fillRect(20, 20, 200, 20); g.setColor(Color.GREEN); g.fillRect(20, 20, life * 2, 20);
                    g.setFont(new Font("Arial", Font.BOLD, 20)); g.setColor(Color.WHITE); g.drawString("Fase: " + nivel, 20, 65);
                }

                // HUD BOSS
                if(bossAtual != null) {
                    g.setColor(Color.BLACK); g.fillRect(WIDTH*SCALE/2 - 200, 50, 400, 30);
                    g.setColor(Color.RED); g.fillRect(WIDTH*SCALE/2 - 200, 50, (int)(400 * (bossAtual.vida / (double)bossAtual.maxVida)), 30);
                    g.setColor(Color.WHITE); g.drawRect(WIDTH*SCALE/2 - 200, 50, 400, 30);
                    drawCenteredString(g, "CHEFE FINAL", WIDTH*SCALE, 45);
                }

                if(isPaused) {
                    g.setColor(new Color(0,0,0,150)); g.fillRect(0,0,WIDTH*SCALE, HEIGHT*SCALE);
                    g.setColor(Color.WHITE); g.setFont(new Font("Arial", Font.BOLD, 50));
                    drawCenteredString(g, "PAUSADO", WIDTH*SCALE, HEIGHT*SCALE/2);
                }

                if(life <= 0) { g.setFont(new Font("Arial", Font.BOLD, 50)); g.setColor(Color.RED); drawCenteredString(g, "GAME OVER", WIDTH*SCALE, HEIGHT*SCALE/2); g.setFont(new Font("Arial", Font.BOLD, 20)); drawCenteredString(g, "Enter para reiniciar", WIDTH*SCALE, HEIGHT*SCALE/2 + 60); }
                else if(showMessageTime > 0) { 
                    g.setFont(new Font("Arial", Font.BOLD, 40)); g.setColor(Color.WHITE); 
                    if(nivel == 4) drawCenteredString(g, "BOSS FINAL!", WIDTH*SCALE, HEIGHT*SCALE/2);
                    else drawCenteredString(g, "Fase " + nivel + " - Vida Restaurada!", WIDTH*SCALE, HEIGHT*SCALE/2);
                }
            }
        }

        g.dispose();
        bs.show();
    }

    public void drawCenteredString(Graphics g, String text, int width, int y) {
        FontMetrics metrics = g.getFontMetrics(g.getFont());
        int x = (width - metrics.stringWidth(text)) / 2;
        g.drawString(text, x, y);
    }

    public void keyPressed(KeyEvent e) {
        if(gameState.equals("MENU")) {
            if(e.getKeyCode() == KeyEvent.VK_DOWN || e.getKeyCode() == KeyEvent.VK_S) { currentOption++; if(currentOption >= menuOptions.length) currentOption = 0; }
            if(e.getKeyCode() == KeyEvent.VK_UP || e.getKeyCode() == KeyEvent.VK_W) { currentOption--; if(currentOption < 0) currentOption = menuOptions.length - 1; }
        }
        else if(gameState.equals("CHAR_SELECT")) {
            if(e.getKeyCode() == KeyEvent.VK_RIGHT || e.getKeyCode() == KeyEvent.VK_D) { charSelecionado++; if(charSelecionado>2) charSelecionado=0; carregarPersonagem(); }
            if(e.getKeyCode() == KeyEvent.VK_LEFT || e.getKeyCode() == KeyEvent.VK_A) { charSelecionado--; if(charSelecionado<0) charSelecionado=2; carregarPersonagem(); }
        }
        else if(gameState.equals("GAME")) {
            if(e.getKeyCode() == KeyEvent.VK_ESCAPE) isPaused = !isPaused;
            if(isPaused) return;
            if(e.getKeyCode() == KeyEvent.VK_D || e.getKeyCode() == KeyEvent.VK_RIGHT) right = true;
            else if(e.getKeyCode() == KeyEvent.VK_A || e.getKeyCode() == KeyEvent.VK_LEFT) left = true;
            else if(e.getKeyCode() == KeyEvent.VK_W || e.getKeyCode() == KeyEvent.VK_SPACE) jump = true;
            else if(e.getKeyCode() == KeyEvent.VK_E || e.getKeyCode() == KeyEvent.VK_Q) attack = true;
        }
    }

    public void keyReleased(KeyEvent e) {
        if(gameState.equals("MENU")) {
            if(e.getKeyCode() == KeyEvent.VK_ENTER) {
                if(currentOption == 0) { nivel=1; life=100; iniciarNivel(1); gameState = "GAME"; } 
                else if(currentOption == 1) gameState = "CHAR_SELECT";
                else if(currentOption == 2) gameState = "CREDITS";
                else if(currentOption == 3) System.exit(0); 
            }
        }
        else if(gameState.equals("CHAR_SELECT") || gameState.equals("CREDITS")) {
            if(e.getKeyCode() == KeyEvent.VK_ENTER) { gameState = "MENU"; }
        }
        else if(gameState.equals("GAME")) {
            if(e.getKeyCode() == KeyEvent.VK_D || e.getKeyCode() == KeyEvent.VK_RIGHT) right = false;
            else if(e.getKeyCode() == KeyEvent.VK_A || e.getKeyCode() == KeyEvent.VK_LEFT) left = false;
            else if(e.getKeyCode() == KeyEvent.VK_W || e.getKeyCode() == KeyEvent.VK_SPACE) jump = false;
            else if(e.getKeyCode() == KeyEvent.VK_E || e.getKeyCode() == KeyEvent.VK_Q) { attack = false; attackPressed = false; } 
            if(life <= 0 || nivel == 5) { if(e.getKeyCode() == KeyEvent.VK_ENTER) { iniciarNivel(1); life=100; gameState="GAME"; } }
        }
    }
    public void keyTyped(KeyEvent e) {}
    public static void main(String[] args) { new Game().start(); }
}