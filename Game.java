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
import java.io.BufferedInputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.Random;
import javax.imageio.ImageIO;
import javax.sound.sampled.AudioInputStream;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.Clip;
import javax.sound.sampled.FloatControl;
import javax.swing.JFrame; 

public class Game extends Canvas implements Runnable, KeyListener {

    public static JFrame frame;
    private boolean isRunning = true;
    public boolean isPaused = false;
    public boolean debugMode = false;
    
    private final int WIDTH = 320;  
    private final int HEIGHT = 180; 
    private final int SCALE = 5;    

    // --- FÍSICA ---
    private final double GRAVITY = 0.6; 
    private final double MAX_VSPD = 12.0;
    private final double JUMP_FORCE = -13.0;
    private final int AJUSTE_VISUAL_Y = 55; 

    // IMAGENS PLAYER
    private BufferedImage[] heroIdle, heroRun, heroJump, heroHit, heroDeath;
    private BufferedImage[] heroAttack1, heroAttack2, heroAttack3; 
    private BufferedImage[] currentAnim; 
    
    // IMAGENS INIMIGOS
    private BufferedImage[] skelWarriorIdle, skelWarriorWalk, skelWarriorAttack;
    private BufferedImage[] skelArcherIdle, skelArcherWalk, skelArcherAttack;
    private BufferedImage[] skelSpearmanIdle, skelSpearmanWalk, skelSpearmanAttack;
    private BufferedImage[] mageIdle, mageRun, mageAttack;
    private BufferedImage[] bossIdle, bossWalk, bossAttack;
    
    // MORTES (Cada inimigo tem sua própria animação)
    private BufferedImage[] skelWarriorDead;
    private BufferedImage[] skelArcherDead;
    private BufferedImage[] skelSpearmanDead;
    private BufferedImage[] mageEvilDead;
    private BufferedImage[] bossDead;
    
    private BufferedImage arrowImg, magicBallImg;
    private BufferedImage background1, background2, background3, menuImage; 
    public BufferedImage previewChar; 

    public Sound backgroundMusic;
    public Sound attackSound;

    public String gameState = "MENU"; 
    public String[] menuOptions = {"JOGAR", "COMO JOGAR", "PERSONAGENS", "CRÉDITOS", "SAIR"}; 
    public int currentOption = 0;
    public int charSelecionado = 0; 
    public String[] nomesChar = {"MAGO", "FEITICEIRA", "VLAD"}; // Player 1, 2, 3

    public ArrayList<Rectangle> plataformas = new ArrayList<>();
    public ArrayList<Particle> particles = new ArrayList<>();
    public ArrayList<Inimigo> inimigos = new ArrayList<>();
    public ArrayList<Projectile> projectiles = new ArrayList<>(); 

    // JOGADOR
    public double x = 100, y = 500; 
    public int speed = 4; 
    public double vspd = 0;
    public boolean isJumping = false;
    public int dir = 1; 
    public boolean right, left, jump, attack; 
    public boolean attackPressed = false;
    public boolean isJumpAttacking = false; 
    public boolean isAttacking = false;
    public int comboCount = 0; 
    public int shockwaveFrames = 0; 
    public Rectangle shockwaveBox = null; 

    public int maxLife = 100;
    public int life = 100;
    public boolean isDamaged = false; 
    public int damageFrames = 0; 
    public boolean isDead = false;

    public int animFrames = 0;
    public int animIndex = 0;
    public int nivel = 1; 
    public int showMessageTime = 0;
    public boolean isMoving = false; 
    public Random rand = new Random(); 

    public final int CHAO_FASE_1 = 680; 
    public final int CHAO_FASE_2 = 630; 
    public final int CHAO_BOSS = 630;   

    public int getAlturaTerreno(int xAtual) {
        if (nivel == 4) return CHAO_BOSS;
        if (nivel >= 2) return CHAO_FASE_2; 
        int baseHeight = 0;
        if(xAtual < 300) baseHeight = 610; 
        else if(xAtual < 800) baseHeight = 610 - (int)((xAtual - 300) * 0.15); 
        else if(xAtual < 1200) {
            int alturaBaixa = 610 - (int)((800 - 300) * 0.15);
            if(xAtual < 1000) baseHeight = alturaBaixa;
            else baseHeight = alturaBaixa - (int)((xAtual - 1000) * 0.1); 
        }
        else baseHeight = 520; 
        return baseHeight + 80;
    }

    // --- CLASSES INTERNAS ---
    public class Projectile {
        public double x, y, dx;
        public int lifeTime = 200;
        public int type; 
        public Projectile(double x, double y, int dir, int type) {
            this.x = x; this.y = y; this.type = type;
            this.dx = dir * (type == 0 ? 8 : 6); 
        }
        public void tick() { x += dx; lifeTime--; }
        public void render(Graphics g) {
            if(type == 0 && arrowImg != null) { 
                // FLECHA - Sempre usa a imagem PNG
                if(dx > 0) g.drawImage(arrowImg, (int)x, (int)y, 64, 16, null);
                else g.drawImage(arrowImg, (int)x + 64, (int)y, -64, 16, null);
            } else if(type == 1 && magicBallImg != null) { 
                // BOLA MÁGICA
                g.drawImage(magicBallImg, (int)x, (int)y, 32, 32, null);
            } else {
                // Fallback apenas para projéteis desconhecidos (não flecha)
                if(type != 0) {
                    g.setColor(type == 1 ? Color.CYAN : Color.YELLOW);
                    g.fillRect((int)x, (int)y, 20, 5);
                }
            }
        }
        public Rectangle getBounds() { return new Rectangle((int)x, (int)y, 20, 20); }
    }

    public class Inimigo {
        public double x, y;
        public int tipo, vida, maxVida, cooldown = 0;
        public double vspd = 0, velocidade = 1.0; 
        public String state = "WALK"; 
        public int animIndex = 0, animFrames = 0, facing = 1; 
        public Inimigo(int x, int y, int tipo) {
            this.x = x; this.y = y; this.tipo = tipo;
            if(tipo == 1) { this.maxVida = 180; this.velocidade = 1.5; }      // Warrior - vida aumentada
            else if(tipo == 2) { this.maxVida = 140; this.velocidade = 1.0; }  // Archer - vida aumentada + velocidade
            else if(tipo == 3) { this.maxVida = 160; this.velocidade = 1.2; }  // Mage - vida aumentada
            else if(tipo == 4) { this.maxVida = 200; this.velocidade = 1.0; }  // Spearman - vida aumentada
            else if(tipo == 99) { this.maxVida = 800; this.velocidade = 2.5; } // Boss - vida reduzida para facilitar
            this.vida = this.maxVida;
        }
    }

    public class Particle {
        public double x, y, dx, dy;
        public int life, maxLife, size;
        public Color color;
        public Particle(int x, int y, Color c, int life) {
            this.x = x; this.y = y; this.color = c; this.life = life; this.maxLife = life;
            this.dx = (rand.nextGaussian() * 0.5); this.dy = (rand.nextGaussian() * 0.5) - 0.5; this.size = rand.nextInt(3) + 2;
        }
        public void tick() { x += dx; y += dy; life--; }
        public void render(Graphics g) {
            float alpha = (float)life / maxLife; if (alpha < 0f) alpha = 0f; if (alpha > 1f) alpha = 1f;
            g.setColor(new Color(color.getRed(), color.getGreen(), color.getBlue(), (int)(alpha*255)));
            g.fillRect((int)x, (int)y, size, size);
        }
    }

    public class Sound {
        private Clip clip;
        public Sound(String name) {
            try {
                File f = new File("assets/" + name);
                if (f.exists()) {
                    InputStream is = new BufferedInputStream(new FileInputStream(f));
                    AudioInputStream ais = AudioSystem.getAudioInputStream(is);
                    clip = AudioSystem.getClip(); clip.open(ais);
                    try { FloatControl gainControl = (FloatControl) clip.getControl(FloatControl.Type.MASTER_GAIN); gainControl.setValue(-10.0f); } catch(Exception e){}
                }
            } catch (Exception e) {}
        }
        public void play() { try { if(clip!=null) { if(clip.isRunning()) clip.stop(); clip.setFramePosition(0); clip.start(); } } catch(Exception e){} }
        public void loop() { try { if(clip!=null) clip.loop(Clip.LOOP_CONTINUOUSLY); } catch(Exception e){} }
    }

    // --- CARREGAMENTO CORRIGIDO PARA LER PASTAS ---
    public BufferedImage[] carregarAnimacaoDePasta(String path) {
        try {
            File folder = new File(path);
            if(!folder.exists() || !folder.isDirectory()) {
                System.out.println("❌ Pasta não encontrada: " + path);
                // Retorna placeholder para evitar crash
                BufferedImage placeholder = new BufferedImage(32, 32, BufferedImage.TYPE_INT_RGB);
                Graphics gPlaceholder = placeholder.getGraphics();
                gPlaceholder.setColor(Color.MAGENTA);
                gPlaceholder.fillRect(0, 0, 32, 32);
                gPlaceholder.dispose();
                return new BufferedImage[]{placeholder};
            }

            File[] files = folder.listFiles((dir, name) -> name.toLowerCase().endsWith(".png"));
            if(files == null || files.length == 0) {
                System.out.println("⚠️ Pasta vazia: " + path);
                // Retorna placeholder para evitar crash
                BufferedImage placeholder = new BufferedImage(32, 32, BufferedImage.TYPE_INT_RGB);
                Graphics gPlaceholder = placeholder.getGraphics();
                gPlaceholder.setColor(Color.ORANGE);
                gPlaceholder.fillRect(0, 0, 32, 32);
                gPlaceholder.dispose();
                return new BufferedImage[]{placeholder};
            }

            // Ordena os arquivos (Run1, Run2, Run3...)
            Arrays.sort(files, Comparator.comparing(File::getName));

            BufferedImage[] sprites = new BufferedImage[files.length];
            for(int i = 0; i < files.length; i++) {
                sprites[i] = ImageIO.read(files[i]);
                System.out.println("✓ Carregado: " + files[i].getName());
            }
            System.out.println("✓ Total de frames em " + path + ": " + sprites.length);
            return sprites;
        } catch(Exception e) {
            System.out.println("❌ Erro ao carregar: " + path + " - " + e.getMessage());
            e.printStackTrace();
            // Retorna placeholder para evitar crash
            BufferedImage placeholder = new BufferedImage(32, 32, BufferedImage.TYPE_INT_RGB);
            Graphics gPlaceholder = placeholder.getGraphics();
            gPlaceholder.setColor(Color.RED);
            gPlaceholder.fillRect(0, 0, 32, 32);
            gPlaceholder.dispose();
            return new BufferedImage[]{placeholder};
        }
    }

    public BufferedImage tentarCarregarImagem(String path) {
        try { 
            File f = new File(path);
            if(!f.exists()) {
                System.out.println("❌ Arquivo não encontrado: " + path);
                return null;
            }
            BufferedImage img = ImageIO.read(f);
            if(img != null) {
                System.out.println("✓ Background carregado: " + path + " (" + img.getWidth() + "x" + img.getHeight() + ")");
            } else {
                System.out.println("❌ Falha ao ler imagem: " + path);
            }
            return img;
        } catch(Exception e) { 
            System.out.println("❌ Erro ao carregar " + path + ": " + e.getMessage());
            return null; 
        }
    }

    public Game() {
        System.out.println("===========================================");
        System.out.println("    NIGHTBORNE: V12.0 (CARREGADOR DE PASTAS)");
        System.out.println("===========================================");
        this.addKeyListener(this);
        this.setPreferredSize(new Dimension(WIDTH * SCALE, HEIGHT * SCALE));
        initFrame();
        try {
            // Backgrounds e UI
            System.out.println("\n[CARREGANDO BACKGROUNDS E CENÁRIOS...]");
            background1 = tentarCarregarImagem("assets/cenario/Background1.png");
            background2 = tentarCarregarImagem("assets/cenario/Background2.png");
            background3 = tentarCarregarImagem("assets/cenario/Backgound 3.png");
            menuImage = tentarCarregarImagem("assets/cenario/Menu.png");

            System.out.println("\n[CARREGANDO INIMIGOS...]");
            // --- CARREGAR INIMIGOS (Baseado na estrutura REAL de PASTAS) ---
            // Skeleton Warrior
            System.out.println("→ Skeleton Warrior:");
            skelWarriorIdle = carregarAnimacaoDePasta("assets/inimgos/skeletons/Skeleton_Warrior/idle");
            skelWarriorWalk = carregarAnimacaoDePasta("assets/inimgos/skeletons/Skeleton_Warrior/walk");
            skelWarriorAttack = carregarAnimacaoDePasta("assets/inimgos/skeletons/Skeleton_Warrior/attack");
            skelWarriorDead = carregarAnimacaoDePasta("assets/inimgos/skeletons/Skeleton_Warrior/dead");

            // Skeleton Arqueiro
            System.out.println("\n→ Skeleton Arqueiro:");
            String archerPath = "assets/inimgos/skeletons/Skeleton_Arqueiro/";
            skelArcherIdle = carregarAnimacaoDePasta(archerPath + "idle");
            skelArcherWalk = carregarAnimacaoDePasta(archerPath + "walk");
            
            // Tenta carregar animação de ataque (múltiplas opções)
            System.out.println("  Tentando carregar animação de ataque do Arqueiro...");
            skelArcherAttack = carregarAnimacaoDePasta(archerPath + "shot1");
            if(skelArcherAttack == null || skelArcherAttack.length == 0 || skelArcherAttack[0].getWidth() == 32) {
                System.out.println("  → Tentando 'shot2'...");
                skelArcherAttack = carregarAnimacaoDePasta(archerPath + "shot2");
            }
            if(skelArcherAttack == null || skelArcherAttack.length == 0 || skelArcherAttack[0].getWidth() == 32) {
                System.out.println("  → Tentando 'attack1'...");
                skelArcherAttack = carregarAnimacaoDePasta(archerPath + "attack1");
            }
            if(skelArcherAttack == null || skelArcherAttack.length == 0 || skelArcherAttack[0].getWidth() == 32) {
                System.out.println("  → Tentando 'attack2'...");
                skelArcherAttack = carregarAnimacaoDePasta(archerPath + "attack2");
            }
            if(skelArcherAttack == null || skelArcherAttack.length == 0 || skelArcherAttack[0].getWidth() == 32) {
                System.out.println("  → Tentando 'attack3'...");
                skelArcherAttack = carregarAnimacaoDePasta(archerPath + "attack3");
            }
            
            if(skelArcherAttack != null && skelArcherAttack.length > 0) {
                System.out.println("  ✓ Animação de ataque carregada com " + skelArcherAttack.length + " frames");
            } else {
                System.out.println("  ❌ ERRO: Nenhuma animação de ataque encontrada!");
            }
            
            skelArcherDead = carregarAnimacaoDePasta(archerPath + "dead");
            
            // Skeleton Spearman
            System.out.println("\n→ Skeleton Spearman:");
            String spearmanPath = "assets/inimgos/skeletons/Skeleton_Spearman/";
            skelSpearmanIdle = carregarAnimacaoDePasta(spearmanPath + "idle");
            skelSpearmanWalk = carregarAnimacaoDePasta(spearmanPath + "walk");
            skelSpearmanAttack = carregarAnimacaoDePasta(spearmanPath + "attack");
            skelSpearmanDead = carregarAnimacaoDePasta(spearmanPath + "dead");
            
            // Mage Evil
            System.out.println("\n→ Mage Evil:");
            String magePath = "assets/inimgos/mago_evil/";
            mageIdle = carregarAnimacaoDePasta(magePath + "idle");
            mageRun = carregarAnimacaoDePasta(magePath + "run");
            mageAttack = carregarAnimacaoDePasta(magePath + "attack_1");
            if(mageAttack == null || mageAttack[0].getWidth() == 32) {
                System.out.println("  (Tentando 'attack' ao invés de 'attack_1')");
                mageAttack = carregarAnimacaoDePasta(magePath + "attack");
            }
            mageEvilDead = carregarAnimacaoDePasta(magePath + "dead");
            
            // Boss
            System.out.println("\n→ Minotaur Boss:");
            String bossPath = "assets/inimgos/minotaur_1boss/";
            bossIdle = carregarAnimacaoDePasta(bossPath + "idle");
            bossWalk = carregarAnimacaoDePasta(bossPath + "walk");
            bossAttack = carregarAnimacaoDePasta(bossPath + "attack");
            bossDead = carregarAnimacaoDePasta(bossPath + "dead");

            // Projéteis
            System.out.println("\n[CARREGANDO PROJÉTEIS...]");
            arrowImg = tentarCarregarImagem("assets/inimgos/skeletons/Skeleton_Arqueiro/arrow/Arrow.png");
            if(arrowImg == null) arrowImg = tentarCarregarImagem("assets/inimgos/skeletons/Skeleton_Arqueiro/arrow/arrow.png");
            if(arrowImg == null) arrowImg = tentarCarregarImagem(archerPath + "arrow/Arrow.png");
            if(arrowImg == null) arrowImg = tentarCarregarImagem("assets/inimgos/skeletons/Arrow.png");
            magicBallImg = tentarCarregarImagem(magePath + "Magic_sphere.png");

            // Fallbacks de segurança
            if(skelArcherWalk == null || skelArcherWalk[0].getWidth() == 32) skelArcherWalk = skelWarriorWalk;
            if(skelArcherIdle == null || skelArcherIdle[0].getWidth() == 32) skelArcherIdle = skelWarriorIdle;
            if(skelSpearmanWalk == null || skelSpearmanWalk[0].getWidth() == 32) skelSpearmanWalk = skelWarriorWalk;
            if(skelSpearmanIdle == null || skelSpearmanIdle[0].getWidth() == 32) skelSpearmanIdle = skelWarriorIdle;
            if(skelSpearmanAttack == null || skelSpearmanAttack[0].getWidth() == 32) skelSpearmanAttack = skelWarriorAttack;
            
            System.out.println("\n[CARREGANDO SONS...]");
            backgroundMusic = new Sound("music.wav"); 
            attackSound = new Sound("attack.wav"); 
            if(backgroundMusic != null) backgroundMusic.loop();
            
            System.out.println("\n✓ CARREGAMENTO CONCLUÍDO!");
            System.out.println("===========================================\n");
        } catch (Exception e) { 
            System.out.println("❌ Erro no carregamento: " + e.getMessage()); 
            e.printStackTrace();
        }

        plataformas.add(new Rectangle(220, 460 + 80, 200, 20)); 
        plataformas.add(new Rectangle(850, 340 + 80, 300, 20)); 
        plataformas.add(new Rectangle(1200, 490 + 80, 200, 20)); 
        carregarPersonagem(); 
        iniciarNivel(1);
    }

    public void carregarPersonagem() {
        String pFolder = "player_" + (charSelecionado + 1);
        String basePath = "assets/players/" + pFolder + "/";
        
        System.out.println("\n========================================");
        System.out.println("  CARREGANDO PERSONAGEM: " + nomesChar[charSelecionado]);
        System.out.println("  Pasta: " + pFolder);
        System.out.println("========================================");

        // Carrega animações das pastas (idle, run, jump, etc.)
        heroIdle = carregarAnimacaoDePasta(basePath + "idle"); 
        heroRun = carregarAnimacaoDePasta(basePath + "run"); 
        heroJump = carregarAnimacaoDePasta(basePath + "jump");
        heroHit = carregarAnimacaoDePasta(basePath + "hurt");
        heroDeath = carregarAnimacaoDePasta(basePath + "dead");
        
        heroAttack1 = carregarAnimacaoDePasta(basePath + "attack_1");
        heroAttack2 = carregarAnimacaoDePasta(basePath + "attack_2");
        heroAttack3 = carregarAnimacaoDePasta(basePath + "attack_3");
        
        // Fallback Crítico (se falhar TUDO, usa quadrado de emergência)
        if(heroIdle == null || heroIdle[0].getWidth() == 32) {
            System.out.println("❌ ERRO CRÍTICO: Nenhuma animação carregada para " + pFolder);
            System.out.println("   Usando fallback de emergência...");
            BufferedImage emergency = new BufferedImage(64, 64, BufferedImage.TYPE_INT_RGB);
            Graphics gEmergency = emergency.getGraphics(); 
            gEmergency.setColor(Color.MAGENTA); 
            gEmergency.fillRect(0, 0, 64, 64);
            gEmergency.setColor(Color.WHITE);
            gEmergency.drawString("ERRO", 15, 35);
            gEmergency.dispose();
            heroIdle = new BufferedImage[]{emergency};
            heroRun = heroIdle;
            heroAttack1 = heroIdle;
        }
        
        // Fallbacks padrão
        if(heroRun == null || heroRun[0].getWidth() == 32) heroRun = heroIdle;
        if(heroJump == null || heroJump[0].getWidth() == 32) heroJump = heroIdle;
        if(heroAttack1 == null || heroAttack1[0].getWidth() == 32) heroAttack1 = heroIdle;
        if(heroAttack2 == null || heroAttack2[0].getWidth() == 32) heroAttack2 = heroAttack1;
        if(heroAttack3 == null || heroAttack3[0].getWidth() == 32) heroAttack3 = heroAttack1;
        if(heroHit == null || heroHit[0].getWidth() == 32) heroHit = heroIdle;
        if(heroDeath == null || heroDeath[0].getWidth() == 32) heroDeath = heroIdle;

        currentAnim = heroIdle;
        previewChar = heroIdle[0];
        
        System.out.println("✓ Personagem carregado com sucesso!");
        System.out.println("========================================\n");
    }

    public void initFrame() {
        frame = new JFrame("NightBorne: Reborn");
        frame.add(this); frame.setResizable(false); frame.pack(); frame.setLocationRelativeTo(null); frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE); frame.setVisible(true);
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
            boolean shouldRender = false;
            while (delta >= 1) { tick(); delta--; shouldRender = true; }
            if(shouldRender) render(); 
            try { Thread.sleep(5); } catch(InterruptedException e) {}
        }
    }

    public void iniciarNivel(int n) {
        nivel = n; inimigos.clear(); projectiles.clear();
        x = 100; vspd = 0; isDead = false;
        y = getAlturaTerreno((int)x) - 100; 
        isJumpAttacking = false; isAttacking = false;
        currentAnim = heroIdle;
        
        // RESTAURA VIDA COMPLETAMENTE
        life = maxLife;
        isDamaged = false;
        damageFrames = 0;
        comboCount = 0;
        
        if(n == 1) { 
            // Tipo 1 = Warrior, Tipo 2 = Archer, Tipo 4 = Spearman
            inimigos.add(new Inimigo(800, 600, 1));  // Skeleton Warrior
            inimigos.add(new Inimigo(1300, 500, 2)); // Skeleton Arqueiro
        }
        else if(n == 2) { 
            int chao = CHAO_FASE_2; 
            inimigos.add(new Inimigo(600, chao, 4));  // Skeleton Spearman
            inimigos.add(new Inimigo(1000, chao, 2)); // Skeleton Arqueiro
            inimigos.add(new Inimigo(1400, chao, 1)); // Skeleton Warrior
        }
        else if(n == 3) { 
            int chao = CHAO_FASE_2; 
            inimigos.add(new Inimigo(500, chao, 4));  // Skeleton Spearman
            inimigos.add(new Inimigo(900, chao, 2));  // Skeleton Arqueiro
            inimigos.add(new Inimigo(1200, chao, 1)); // Skeleton Warrior
            inimigos.add(new Inimigo(1500, chao, 4)); // Skeleton Spearman
        }
        else if(n == 4) { 
             int chaoBoss = CHAO_BOSS; 
             inimigos.add(new Inimigo(1100, chaoBoss, 99)); // Boss Minotaur
        }
    }

    public Rectangle getPlayerBox() {
        int drawXOffset = (charSelecionado == 2) ? 70 : 100; 
        BufferedImage sprite = null;
        if (currentAnim != null && currentAnim.length > 0) {
            int idx = Math.max(0, Math.min(animIndex, currentAnim.length - 1));
            sprite = currentAnim[idx];
        }
        if (sprite == null) sprite = previewChar;
        int spriteW = sprite != null ? sprite.getWidth() : 32;
        int spriteH = sprite != null ? sprite.getHeight() : 32;
        int drawX = (int)x - drawXOffset;
        int drawY = (int)y - AJUSTE_VISUAL_Y;
        int boxW = Math.max(40, spriteW / 4); 
        int boxH = Math.max(60, (int)(spriteH * 0.6)); 
        return new Rectangle(drawX + (spriteW - boxW) / 2, drawY + spriteH - boxH, boxW, boxH);
    }

    public void checarDanoNoPlayer(Rectangle hitboxInimigo, int dano) {
        if(isDamaged || life <= 0) return; 
        Rectangle playerBox = getPlayerBox();
        if(playerBox.intersects(hitboxInimigo)) {
            life -= dano;
            if(life < 0) life = 0;
            isDamaged = true;
            damageFrames = 0;
            
            // Toca som de dano (se disponível)
            // if(hitSound != null) hitSound.play();
            
            // Mostra animação de dano se disponível e não estiver atacando
            if(heroHit != null && !isAttacking) {
                currentAnim = heroHit;
                animIndex = 0;
                animFrames = 0;
            }
        }
    }

    public void checarAtaqueNormalEmTodos() {
        int range = 150; Rectangle ataqueBox = new Rectangle((int)x + (dir == 1 ? 50 : -100), (int)y - 100, range, 100); 
        if(debugMode) { shockwaveBox = ataqueBox; shockwaveFrames = 5; }
        aplicarDano(ataqueBox, 15); // Reduzido de 25 para 15 
    }

    public void aplicarDano(Rectangle areaDeDano, int dano) {
        for(int i = 0; i < inimigos.size(); i++) {
            Inimigo en = inimigos.get(i); Rectangle inimigoBox = new Rectangle((int)en.x + 40, (int)en.y - 100, 60, 100); 
            if(areaDeDano.intersects(inimigoBox)) { 
                en.vida -= dano; 
                if(x < en.x) en.x += 20; else en.x -= 20; 
                if(en.vida <= 0) { en.state = "DEAD"; en.animIndex = 0; en.animFrames = 0; } 
            }
        }
    }

    public void tick() {
        if(gameState.equals("MENU") || gameState.equals("CHAR_SELECT") || gameState.equals("GAME_OVER") || gameState.equals("HOW_TO_PLAY") || gameState.equals("CREDITS")) return;
        if(isPaused) return;

        if(rand.nextInt(100) < 10) {
            int px = rand.nextInt(WIDTH * SCALE); int py = rand.nextInt(HEIGHT * SCALE);
            Color c = new Color(200, 200, 255); if(nivel == 4) c = new Color(255, 100, 100);
            particles.add(new Particle(px, py, c, 50 + rand.nextInt(50)));
        }
        for(int i = 0; i < particles.size(); i++) {
            particles.get(i).tick();
            if(particles.get(i).life <= 0) { particles.remove(i); i--; }
        }

        for(int i = 0; i < projectiles.size(); i++) {
            Projectile p = projectiles.get(i); p.tick();
            if(p.lifeTime <= 0) { projectiles.remove(i); i--; continue; }
            if(getPlayerBox().intersects(p.getBounds())) { life -= (p.type == 0 ? 10 : 20); isDamaged = true; projectiles.remove(i); i--; }
        }

        if(life <= 0) {
            if(!isDead) {
                isDead = true;
                animIndex = 0;
                animFrames = 0;
                // Garante que a animação de morte seja carregada
                if(heroDeath != null && heroDeath.length > 0) {
                    currentAnim = heroDeath;
                } else {
                    currentAnim = heroIdle;
                }
            }
            
            // Anima a morte
            if(currentAnim != null && currentAnim.length > 0) {
                animFrames++;
                if(animFrames > 8) {
                    animFrames = 0;
                    if(animIndex < currentAnim.length - 1) {
                        animIndex++;
                    } else {
                        // Animação completa, vai para game over
                        gameState = "GAME_OVER";
                    }
                }
            } else {
                gameState = "GAME_OVER";
            }
            return;
        }

        if(isDamaged) { damageFrames++; if(damageFrames == 60) { isDamaged = false; damageFrames = 0; } }

        if(attack && !attackPressed) {
            attackPressed = true; 
            if(!isAttacking) {
                isAttacking = true;
                if(charSelecionado == 0) {
                    comboCount++; if(comboCount > 3) comboCount = 1;
                    if(comboCount == 1) currentAnim = heroAttack1;
                    else if(comboCount == 2) currentAnim = heroAttack2;
                    else if(comboCount == 3) currentAnim = (heroAttack3 != null) ? heroAttack3 : heroAttack1;
                } else { currentAnim = heroAttack1; }
                animIndex = 0; animFrames = 0;
                if(attackSound != null) attackSound.play();
            }
        }

        isMoving = false; 
        if(right) { x += speed; dir = 1; isMoving = true; } 
        else if(left) { x -= speed; dir = -1; isMoving = true; }

        if(jump) { if(!isJumping) { vspd = JUMP_FORCE; isJumping = true; } }
        
        vspd += GRAVITY; if(vspd > MAX_VSPD) vspd = MAX_VSPD; y += vspd; 
        int alturaChaoAtual = getAlturaTerreno((int)x);
        if(y >= alturaChaoAtual) { y = alturaChaoAtual; vspd = 0; isJumping = false; }
        
        if(isAttacking && currentAnim != null && animIndex >= 0 && animIndex <= 3) checarAtaqueNormalEmTodos();

        animFrames++; 
        int animSpeed = 25; 
        if(isAttacking) {
            animSpeed = 10;
            if(currentAnim != null && animFrames > animSpeed) { 
                animFrames = 0; animIndex++; 
                int maxFrames = currentAnim.length;
                if(animIndex >= maxFrames) { animIndex = 0; isAttacking = false; if(charSelecionado != 0) comboCount = 0; } 
            }
        } else if(isMoving) {
            animSpeed = 15; currentAnim = heroRun; 
            if(currentAnim != null && animFrames > animSpeed) { animFrames = 0; animIndex++; if(animIndex >= currentAnim.length) animIndex = 0; }
        } else {
            currentAnim = heroIdle;
            if(currentAnim != null && animFrames > animSpeed) { animFrames = 0; animIndex++; if(animIndex >= currentAnim.length) animIndex = 0; }
        }
        
        if(currentAnim == null) currentAnim = heroIdle; 
        if(currentAnim != null && animIndex >= currentAnim.length) animIndex = 0;

        // ===== SISTEMA DE COMBATE E IA DOS INIMIGOS (MELHORADO) =====
        for(int i = 0; i < inimigos.size(); i++) {
            Inimigo en = inimigos.get(i); 
            int enAnimSpeed = 25;
            
            // Estado MORTO - Animação de morte
            if(en.state.equals("DEAD")) {
                enAnimSpeed = 15; 
                en.animFrames++;
                if(en.animFrames > enAnimSpeed) { 
                    en.animFrames = 0; 
                    en.animIndex++;
                    int maxFrames = 0;
                    if(en.tipo == 1 && skelWarriorDead != null) maxFrames = skelWarriorDead.length;
                    else if(en.tipo == 2 && skelArcherDead != null) maxFrames = skelArcherDead.length; 
                    else if(en.tipo == 3 && mageEvilDead != null) maxFrames = mageEvilDead.length;
                    else if(en.tipo == 4 && skelSpearmanDead != null) maxFrames = skelSpearmanDead.length;
                    else if(en.tipo == 99 && bossDead != null) maxFrames = bossDead.length;
                    
                    if(maxFrames > 0 && en.animIndex >= maxFrames) { 
                        if(en.tipo == 99) { showMessageTime = 1; nivel = 5; } 
                        else { inimigos.remove(i); i--; } 
                    } else if(maxFrames == 0) { 
                        inimigos.remove(i); i--; 
                    } 
                }
                continue; 
            }
            
            // Incrementa cooldown a cada tick
            if(en.cooldown < 200) en.cooldown++;
            
            // Calcula distância do player
            int dist = (int)Math.abs(x - en.x);
            
            // ===== MÁQUINA DE ESTADOS - IA POR TIPO =====
            
            // TIPO 2: SKELETON ARCHER (Arqueiro - Atira de QUALQUER DISTÂNCIA)
            if(en.tipo == 2) {
                // Verifica se está na mesma altura (mesma fase)
                boolean mesmaFase = Math.abs(en.y - y) < 200;
                
                // Player muito perto - recua rapidamente
                if(dist < 80 && mesmaFase) {
                    if(x < en.x) { 
                        en.x += en.velocidade * 2.5; 
                        en.facing = 1; 
                    } else { 
                        en.x -= en.velocidade * 2.5; 
                        en.facing = -1; 
                    }
                    en.state = "WALK";
                }
                // ATIRA DE QUALQUER DISTÂNCIA (sem limite superior!)
                else if(dist >= 80 && mesmaFase && en.cooldown > 50) {
                    en.state = "ATTACK";
                    en.animIndex = 0;
                    en.animFrames = 0;
                    en.cooldown = 0;
                    en.facing = (x < en.x) ? -1 : 1;
                }
                // Se não está na mesma fase - fica parado
                else if(!mesmaFase) {
                    en.state = "IDLE";
                }
                // Se está longe mas na mesma fase - continua atirando (sem aproximar)
                else {
                    en.state = "IDLE";
                }
            }
            
            // TIPO 3: MAGE EVIL (Mago - Ranged com projéteis mágicos)
            else if(en.tipo == 3) {
                if(dist < 180) {
                    // Recua quando player está perto
                    if(x < en.x) { 
                        en.x += en.velocidade * 1.3; 
                        en.facing = 1; 
                    } else { 
                        en.x -= en.velocidade * 1.3; 
                        en.facing = -1; 
                    }
                    en.state = "WALK";
                }
                else if(dist >= 180 && dist < 500 && en.cooldown > 100) {
                    en.state = "ATTACK";
                    en.animIndex = 0;
                    en.animFrames = 0;
                    en.cooldown = 0;
                    en.facing = (x < en.x) ? -1 : 1;
                }
                else if(dist >= 500 && dist < 700) {
                    if(x < en.x) { 
                        en.x -= en.velocidade; 
                        en.facing = -1; 
                    } else { 
                        en.x += en.velocidade; 
                        en.facing = 1; 
                    }
                    en.state = "WALK";
                }
                else {
                    en.state = "IDLE";
                }
            }
            
            // TIPO 1: SKELETON WARRIOR (Guerreiro - Melee agressivo)
            else if(en.tipo == 1) {
                if(dist < 600) {
                    // Persegue agressivamente
                    if(dist > 70) {
                        if(x < en.x) { 
                            en.x -= en.velocidade; 
                            en.facing = -1; 
                        } else { 
                            en.x += en.velocidade; 
                            en.facing = 1; 
                        }
                        en.state = "WALK";
                    }
                    // Alcance de ataque
                    if(dist <= 70 && en.cooldown > 60) {
                        en.state = "ATTACK";
                        en.animIndex = 0;
                        en.animFrames = 0;
                        en.cooldown = 0;
                        en.facing = (x < en.x) ? -1 : 1;
                    }
                } else {
                    en.state = "IDLE";
                }
            }
            
            // TIPO 4: SKELETON SPEARMAN (Lanceiro - Melee com alcance médio)
            else if(en.tipo == 4) {
                if(dist < 600) {
                    // Persegue mas mantém distância de lança
                    if(dist > 90) {
                        if(x < en.x) { 
                            en.x -= en.velocidade; 
                            en.facing = -1; 
                        } else { 
                            en.x += en.velocidade; 
                            en.facing = 1; 
                        }
                        en.state = "WALK";
                    }
                    // Alcance de lança (maior que espada)
                    if(dist <= 90 && en.cooldown > 70) {
                        en.state = "ATTACK";
                        en.animIndex = 0;
                        en.animFrames = 0;
                        en.cooldown = 0;
                        en.facing = (x < en.x) ? -1 : 1;
                    }
                } else {
                    en.state = "IDLE";
                }
            }
            
            // TIPO 99: BOSS MINOTAUR (Boss - Melee ultra agressivo)
            else if(en.tipo == 99) {
                if(dist < 800) {
                    if(dist > 100) {
                        if(x < en.x) { 
                            en.x -= en.velocidade; 
                            en.facing = -1; 
                        } else { 
                            en.x += en.velocidade; 
                            en.facing = 1; 
                        }
                        en.state = "WALK";
                    }
                    if(dist <= 100 && en.cooldown > 50) {
                        en.state = "ATTACK";
                        en.animIndex = 0;
                        en.animFrames = 0;
                        en.cooldown = 0;
                        en.facing = (x < en.x) ? -1 : 1;
                    }
                } else {
                    en.state = "IDLE";
                }
            }

            // ===== PROCESSAMENTO DE ESTADOS =====
            
            // Estado ATTACK - Animação de ataque
            if(en.state.equals("ATTACK")) {
                enAnimSpeed = 8; 
                en.animFrames++;
                if(en.animFrames > enAnimSpeed) { 
                    en.animFrames = 0; 
                    en.animIndex++;
                    
                    // ===== FRAME DE DISPARO/ATAQUE (Timing preciso) =====
                    
                    // Arqueiro - dispara flecha (frame flexível baseado no tamanho da animação)
                    if(en.tipo == 2) {
                        int maxArcherFrames = (skelArcherAttack != null) ? skelArcherAttack.length : 4;
                        // Dispara no meio da animação (50% dos frames)
                        int frameDisparo = Math.max(1, maxArcherFrames / 2);
                        
                        if(en.animIndex == frameDisparo || en.animIndex == frameDisparo + 1) {
                            double arrowX = en.x + (en.facing == 1 ? 60 : -40);
                            double arrowY = en.y - 50;
                            projectiles.add(new Projectile(arrowX, arrowY, en.facing, 0));
                        }
                    }
                    
                    // Mago - dispara bola mágica no frame 3
                    if(en.tipo == 3 && en.animIndex == 3) {
                        double magicX = en.x + (en.facing == 1 ? 40 : -20);
                        double magicY = en.y - 70;
                        projectiles.add(new Projectile(magicX, magicY, en.facing, 1));
                    }
                    
                    // Warrior - dano corpo-a-corpo no frame 2
                    if(en.tipo == 1 && en.animIndex == 2) {
                        Rectangle hitbox = new Rectangle(
                            (int)en.x + (en.facing == 1 ? 20 : -80), 
                            (int)en.y - 70, 
                            90, 
                            100
                        );
                        checarDanoNoPlayer(hitbox, 12);
                    }
                    
                    // Spearman - dano com lança no frame 2 (maior alcance)
                    if(en.tipo == 4 && en.animIndex == 2) {
                        Rectangle hitbox = new Rectangle(
                            (int)en.x + (en.facing == 1 ? 30 : -110), 
                            (int)en.y - 70, 
                            120, 
                            100
                        );
                        checarDanoNoPlayer(hitbox, 18);
                    }
                    
                    // Boss - dano massivo no frame 3 (HITBOX MELHORADA)
                    if(en.tipo == 99 && en.animIndex == 3) {
                        Rectangle hitbox = new Rectangle(
                            (int)en.x + (en.facing == 1 ? 50 : -180), 
                            (int)en.y - 120, 
                            200, 
                            150
                        );
                        checarDanoNoPlayer(hitbox, 30);
                        System.out.println("🐹 Boss atacou! Hitbox: " + hitbox);
                    }
                    
                    // Determina frames máximos por tipo
                    int maxFrames = 4;
                    if(en.tipo == 1 && skelWarriorAttack != null) maxFrames = skelWarriorAttack.length;
                    else if(en.tipo == 2 && skelArcherAttack != null) maxFrames = skelArcherAttack.length;
                    else if(en.tipo == 3 && mageAttack != null) maxFrames = mageAttack.length;
                    else if(en.tipo == 4 && skelSpearmanAttack != null) maxFrames = skelSpearmanAttack.length;
                    else if(en.tipo == 99 && bossAttack != null) maxFrames = bossAttack.length;
                    
                    // Fim da animação de ataque
                    if(en.animIndex >= maxFrames) { 
                        en.state = "IDLE"; 
                        en.animIndex = 0; 
                    }
                }
            } 
            // Estado WALK - Animação de caminhada
            else if(en.state.equals("WALK")) {
                en.animFrames++;
                if(en.animFrames > 12) { 
                    en.animFrames = 0; 
                    en.animIndex++; 
                    
                    int maxWalkFrames = 6;
                    if(en.tipo == 1 && skelWarriorWalk != null) maxWalkFrames = skelWarriorWalk.length;
                    else if(en.tipo == 2 && skelArcherWalk != null) maxWalkFrames = skelArcherWalk.length;
                    else if(en.tipo == 3 && mageRun != null) maxWalkFrames = mageRun.length;
                    else if(en.tipo == 4 && skelSpearmanWalk != null) maxWalkFrames = skelSpearmanWalk.length;
                    else if(en.tipo == 99 && bossWalk != null) maxWalkFrames = bossWalk.length;
                    
                    if(en.animIndex >= maxWalkFrames) en.animIndex = 0;
                }
            }
            // Estado IDLE - Parado
            else if(en.state.equals("IDLE")) {
                en.animFrames++;
                if(en.animFrames > 20) {
                    en.animFrames = 0;
                    en.animIndex++;
                    
                    int maxIdleFrames = 4;
                    if(en.tipo == 1 && skelWarriorIdle != null) maxIdleFrames = skelWarriorIdle.length;
                    else if(en.tipo == 2 && skelArcherIdle != null) maxIdleFrames = skelArcherIdle.length;
                    else if(en.tipo == 3 && mageIdle != null) maxIdleFrames = mageIdle.length;
                    else if(en.tipo == 4 && skelSpearmanIdle != null) maxIdleFrames = skelSpearmanIdle.length;
                    else if(en.tipo == 99 && bossIdle != null) maxIdleFrames = bossIdle.length;
                    
                    if(en.animIndex >= maxIdleFrames) en.animIndex = 0;
                }
            }

            // Física - Gravidade
            en.vspd += GRAVITY; 
            en.y += en.vspd; 
            int chaoEn = getAlturaTerreno((int)en.x);
            if(en.y >= chaoEn) { 
                en.y = chaoEn; 
                en.vspd = 0; 
            }
        }

        if(inimigos.isEmpty()) { showMessageTime++; if(showMessageTime > 100) { showMessageTime = 0; if(nivel < 4) iniciarNivel(nivel + 1); else if(nivel == 4) { life = 100; nivel = 5; } } }
    }

    public void render() {
        BufferStrategy bs = this.getBufferStrategy();
        if (bs == null) { this.createBufferStrategy(3); return; }
        Graphics g = bs.getDrawGraphics();
        g.setColor(new Color(10, 10, 20)); g.fillRect(0, 0, WIDTH * SCALE, HEIGHT * SCALE);

        if(gameState.equals("MENU")) {
            if(menuImage != null) g.drawImage(menuImage, 0, 0, WIDTH * SCALE, HEIGHT * SCALE, null);
            else { g.setColor(new Color(50, 20, 20)); g.fillRect(0, 0, WIDTH*SCALE, HEIGHT*SCALE); }
            for(Particle p : particles) p.render(g);
            g.setFont(new Font("Arial", Font.BOLD, 30));
            int[] yPos = {330, 390, 450, 510, 570}; 
            for(int i = 0; i < menuOptions.length; i++) {
                g.setColor(i == currentOption ? Color.YELLOW : Color.WHITE);
                drawCenteredString(g, (i==currentOption?"> ":"") + menuOptions[i] + (i==currentOption?" <":""), WIDTH * SCALE, yPos[i]);
            }
        }
        else if(gameState.equals("GAME_OVER") || gameState.equals("CHAR_SELECT")) {
            g.setColor(Color.BLACK); g.fillRect(0,0,WIDTH*SCALE,HEIGHT*SCALE);
            g.setColor(Color.WHITE); g.setFont(new Font("Arial", Font.BOLD, 30));
            if(gameState.equals("GAME_OVER")) {
                drawCenteredString(g, "VOCÊ MORREU", WIDTH*SCALE, 200);
                drawCenteredString(g, "Pressione ENTER para Tentar Novamente", WIDTH*SCALE, 400);
            } else {
                drawCenteredString(g, "SELECIONE SEU HEROI", WIDTH*SCALE, 100);
                if(previewChar != null) g.drawImage(previewChar, WIDTH*SCALE/2 - 64, 150, 128, 128, null);
                else { g.setColor(Color.MAGENTA); g.fillRect(WIDTH*SCALE/2 - 25, 180, 50, 50); }
                g.setColor(Color.YELLOW); drawCenteredString(g, "< " + nomesChar[charSelecionado] + " >", WIDTH*SCALE, 300);
            }
        }
        else if(gameState.equals("HOW_TO_PLAY")) {
            g.setColor(Color.BLACK); g.fillRect(0,0,WIDTH*SCALE,HEIGHT*SCALE);
            g.setColor(new Color(200, 200, 255));
            g.setFont(new Font("Arial", Font.BOLD, 40));
            drawCenteredString(g, "COMO JOGAR", WIDTH*SCALE, 100);
            
            g.setFont(new Font("Arial", Font.PLAIN, 25));
            g.setColor(Color.WHITE);
            g.drawString("A/D - Mover para Esquerda/Direita", 400, 250);
            g.drawString("W - Pular", 400, 300);
            g.drawString("E - Atacar (Combo com 3 golpes)", 400, 350);
            
            g.setColor(Color.YELLOW);
            g.setFont(new Font("Arial", Font.BOLD, 22));
            g.drawString("OBJETIVO: Derrote todos os inimigos e chegue ao Boss!", 250, 450);
            
            g.setColor(Color.CYAN);
            g.setFont(new Font("Arial", Font.BOLD, 22));
            drawCenteredString(g, "Pressione ENTER ou ESC para voltar", WIDTH*SCALE, 650);
        }
        else if(gameState.equals("CREDITS")) {
            g.setColor(Color.BLACK); g.fillRect(0,0,WIDTH*SCALE,HEIGHT*SCALE);
            g.setColor(new Color(255, 215, 0));
            g.setFont(new Font("Arial", Font.BOLD, 45));
            drawCenteredString(g, "CRÉDITOS", WIDTH*SCALE, 100);
            
            g.setFont(new Font("Arial", Font.BOLD, 32));
            g.setColor(Color.CYAN);
            drawCenteredString(g, "DESENVOLVEDORES:", WIDTH*SCALE, 250);
            
            g.setFont(new Font("Arial", Font.PLAIN, 35));
            g.setColor(Color.WHITE);
            drawCenteredString(g, "Anderson Brandao", WIDTH*SCALE, 330);
            drawCenteredString(g, "Fernanda Vogado", WIDTH*SCALE, 400);
            
            g.setColor(Color.GRAY);
            g.setFont(new Font("Arial", Font.ITALIC, 22));
            drawCenteredString(g, "NightBorne: Reborn - 2026", WIDTH*SCALE, 520);
            drawCenteredString(g, "Engine: Java + AWT", WIDTH*SCALE, 560);
            
            g.setColor(Color.YELLOW);
            g.setFont(new Font("Arial", Font.BOLD, 22));
            drawCenteredString(g, "Pressione ENTER ou ESC para voltar", WIDTH*SCALE, 700);
        }
        else if(gameState.equals("VICTORY")) {
            // TELA DE VITÓRIA - O MAL FOI DERROTADO!
            g.setColor(Color.BLACK);
            g.fillRect(0, 0, WIDTH * SCALE, HEIGHT * SCALE);
            
            // Partículas de celebração
            for(Particle p : particles) p.render(g);
            
            // Título principal em DOURADO
            g.setFont(new Font("Arial", Font.BOLD, 80));
            g.setColor(new Color(255, 215, 0)); // Dourado
            drawCenteredString(g, "VITÓRIA!", WIDTH * SCALE, 200);
            
            // Subtítulo em AMARELO
            g.setFont(new Font("Arial", Font.BOLD, 50));
            g.setColor(Color.YELLOW);
            drawCenteredString(g, "O MAL FOI DERROTADO!", WIDTH * SCALE, 300);
            
            // Mensagem de agradecimento
            g.setFont(new Font("Arial", Font.ITALIC, 30));
            g.setColor(Color.WHITE);
            drawCenteredString(g, "Obrigado por Jogar NightBorne: Reborn", WIDTH * SCALE, 420);
            
            // Créditos rápidos
            g.setFont(new Font("Arial", Font.PLAIN, 24));
            g.setColor(new Color(200, 200, 200));
            drawCenteredString(g, "Você provou ser um verdadeiro herói!", WIDTH * SCALE, 500);
            
            // Instruções de retorno
            g.setFont(new Font("Arial", Font.BOLD, 28));
            g.setColor(new Color(255, 255, 100));
            drawCenteredString(g, "Pressione ENTER para Voltar ao Menu", WIDTH * SCALE, 650);
        }
        else if(gameState.equals("GAME")) {
            // BACKGROUND - Renderiza PRIMEIRO para garantir que aparece
            if(nivel == 1 && background1 != null) g.drawImage(background1, 0, 0, WIDTH * SCALE, HEIGHT * SCALE, null);
            else if((nivel == 2 || nivel == 3) && background2 != null) g.drawImage(background2, 0, 0, WIDTH * SCALE, HEIGHT * SCALE, null);
            else if((nivel == 4 || nivel == 5) && background3 != null) g.drawImage(background3, 0, 0, WIDTH * SCALE, HEIGHT * SCALE, null);
            else { g.setColor(Color.BLACK); g.fillRect(0,0,WIDTH*SCALE, HEIGHT*SCALE); }

            for(Particle p : particles) p.render(g);
            for(Projectile p : projectiles) p.render(g);

            for(Inimigo en : inimigos) {
                BufferedImage sprite = null;
                
                // Animações de morte (cada tipo tem a sua)
                if(en.state.equals("DEAD")) {
                    if(en.tipo == 1) sprite = getFrame(skelWarriorDead, en.animIndex);
                    else if(en.tipo == 2) sprite = getFrame(skelArcherDead, en.animIndex);
                    else if(en.tipo == 3) sprite = getFrame(mageEvilDead, en.animIndex);
                    else if(en.tipo == 4) sprite = getFrame(skelSpearmanDead, en.animIndex);
                    else if(en.tipo == 99) sprite = getFrame(bossDead, en.animIndex);
                }
                // Animações de ataque e movimento
                else if(en.tipo == 1) sprite = (en.state.equals("ATTACK")) ? getFrame(skelWarriorAttack, en.animIndex) : getFrame(skelWarriorWalk, en.animIndex);
                else if(en.tipo == 2) sprite = (en.state.equals("ATTACK")) ? getFrame(skelArcherAttack, en.animIndex) : getFrame(skelArcherWalk, en.animIndex);
                else if(en.tipo == 3) sprite = (en.state.equals("ATTACK")) ? getFrame(mageAttack, en.animIndex) : getFrame(mageRun, en.animIndex);
                else if(en.tipo == 4) sprite = (en.state.equals("ATTACK")) ? getFrame(skelSpearmanAttack, en.animIndex) : getFrame(skelSpearmanWalk, en.animIndex);
                // Boss - mostra animação de ataque ou walk
                else if(en.tipo == 99) {
                    if(en.state.equals("ATTACK") && bossAttack != null) {
                        sprite = getFrame(bossAttack, en.animIndex);
                    } else {
                        sprite = getFrame(bossWalk, en.animIndex);
                    }
                }
                
                if(sprite == null) sprite = previewChar;
                
                // Tamanho e posição - BOSS TEM AJUSTE ESPECIAL
                int drawX = (int)en.x; 
                int w = 256; 
                int h = 256;
                int offsetY = AJUSTE_VISUAL_Y;
                
                if(en.tipo == 99) { 
                    w = 320;  // Reduzido de 512 para 320
                    h = 250;  // Reduzido de 400 para 250
                    offsetY = AJUSTE_VISUAL_Y - 30; // Ajustado para novo tamanho
                }
                
                if(en.facing == 1) g.drawImage(sprite, drawX, (int)en.y - offsetY, w, h, null); 
                else g.drawImage(sprite, drawX + w, (int)en.y - offsetY, -w, h, null); 
            }

            // Efeito visual de dano (piscar vermelho)
            if(isDamaged && damageFrames % 10 < 5) {
                g.setColor(new Color(255, 0, 0, 80));
                g.fillRect((int)x - 150, (int)y - 150, 300, 300);
            }
            
            BufferedImage spriteDraw = null;
            if (currentAnim != null && currentAnim.length > 0) {
                int safeIndex = Math.min(animIndex, currentAnim.length - 1);
                if (safeIndex < 0) safeIndex = 0;
                spriteDraw = currentAnim[safeIndex];
            }
            if(spriteDraw != null) {
                int w = 256; int h = 256; int offX = 100;
                if(charSelecionado == 2) { w = 180; h = 180; offX = 70; }
                if (dir == 1) g.drawImage(spriteDraw, (int)x - offX, (int)y - AJUSTE_VISUAL_Y, w, h, null);
                else g.drawImage(spriteDraw, (int)x + offX + w/2, (int)y - AJUSTE_VISUAL_Y, -w, h, null);
            }
            
            // Barra de vida do PLAYER com fundo e borda
            g.setColor(Color.BLACK);
            g.fillRect(18, 18, 204, 24);
            g.setColor(Color.RED);
            g.fillRect(20, 20, 200, 20);
            
            // Barra verde proporcional à vida atual
            int vidaAtual = Math.max(0, Math.min(maxLife, life));
            int larguraBarra = (vidaAtual * 200) / maxLife;
            g.setColor(Color.GREEN);
            g.fillRect(20, 20, larguraBarra, 20);
            
            // Borda da barra
            g.setColor(Color.WHITE);
            g.drawRect(19, 19, 201, 21);
            
            // Texto de vida
            g.setFont(new Font("Arial", Font.BOLD, 14));
            g.setColor(Color.WHITE);
            g.drawString(life + " / " + maxLife, 230, 35);
            
            // BARRA DE VIDA DO BOSS (se Boss estiver vivo no nível atual)
            for(Inimigo boss : inimigos) {
                if(boss.tipo == 99 && !boss.state.equals("DEAD")) {
                    // Posição centralizada no topo da tela
                    int bossBarX = WIDTH / 2 - 250;
                    int bossBarY = 60;
                    int bossBarWidth = 500;
                    int bossBarHeight = 30;
                    
                    // Título "BOSS MINOTAUR"
                    g.setFont(new Font("Arial", Font.BOLD, 20));
                    g.setColor(Color.RED);
                    String bossTitle = "BOSS MINOTAUR";
                    int titleWidth = g.getFontMetrics().stringWidth(bossTitle);
                    g.drawString(bossTitle, WIDTH / 2 - titleWidth / 2, bossBarY - 10);
                    
                    // Fundo preto
                    g.setColor(Color.BLACK);
                    g.fillRect(bossBarX - 2, bossBarY - 2, bossBarWidth + 4, bossBarHeight + 4);
                    
                    // Barra vermelha (fundo)
                    g.setColor(new Color(80, 0, 0));
                    g.fillRect(bossBarX, bossBarY, bossBarWidth, bossBarHeight);
                    
                    // Barra vermelha brilhante (vida atual)
                    int bossVidaAtual = Math.max(0, boss.vida);
                    int bossLarguraBarra = (bossVidaAtual * bossBarWidth) / boss.maxVida;
                    g.setColor(new Color(220, 20, 20));
                    g.fillRect(bossBarX, bossBarY, bossLarguraBarra, bossBarHeight);
                    
                    // Borda dupla dourada (usando retângulos)
                    g.setColor(new Color(255, 215, 0));
                    g.drawRect(bossBarX - 2, bossBarY - 2, bossBarWidth + 4, bossBarHeight + 4);
                    g.drawRect(bossBarX - 3, bossBarY - 3, bossBarWidth + 6, bossBarHeight + 6);
                    
                    // Texto de vida do Boss
                    g.setFont(new Font("Arial", Font.BOLD, 16));
                    g.setColor(Color.WHITE);
                    String bossLifeText = bossVidaAtual + " / " + boss.maxVida;
                    int textWidth = g.getFontMetrics().stringWidth(bossLifeText);
                    g.drawString(bossLifeText, WIDTH / 2 - textWidth / 2, bossBarY + bossBarHeight / 2 + 6);
                    
                    break; // Só mostra barra para o primeiro Boss vivo
                }
            }
            
            if(debugMode) {
                g.setColor(new Color(255,0,0,100)); if(shockwaveBox != null && shockwaveFrames > 0) g.fillRect(shockwaveBox.x, shockwaveBox.y, shockwaveBox.width, shockwaveBox.height); 
                g.setColor(Color.BLUE); Rectangle pb = getPlayerBox(); g.drawRect(pb.x, pb.y, pb.width, pb.height);
            }
        }
        g.dispose();
        bs.show();
    }
    
    private BufferedImage getFrame(BufferedImage[] sheet, int index) {
        if(sheet == null || sheet.length == 0) return null;
        if(index >= sheet.length) return sheet[0];
        return sheet[index];
    }

    public void drawCenteredString(Graphics g, String text, int width, int y) {
        FontMetrics metrics = g.getFontMetrics(g.getFont());
        int x = (width - metrics.stringWidth(text)) / 2;
        g.drawString(text, x, y);
    }

    public void keyPressed(KeyEvent e) {
        int k = e.getKeyCode();
        if(gameState.equals("VICTORY")) {
            if(k == KeyEvent.VK_ENTER) {
                // Resetar jogo e voltar ao menu
                gameState = "MENU";
                nivel = 1;
                life = maxLife;
                x = 100;
                y = 100;
                inimigos.clear();
                projectiles.clear();
                particles.clear();
                isAttacking = false;
                isDamaged = false;
                currentAnim = heroIdle;
                animIndex = 0;
            }
        }
        else if(gameState.equals("MENU")) {
            if(k == KeyEvent.VK_DOWN) { currentOption++; if(currentOption >= menuOptions.length) currentOption=0; }
            if(k == KeyEvent.VK_UP) { currentOption--; if(currentOption < 0) currentOption=menuOptions.length-1; }
            if(k == KeyEvent.VK_ENTER) {
                if(currentOption == 0) { nivel=1; life=100; iniciarNivel(1); gameState="GAME"; }
                else if(currentOption == 1) gameState = "HOW_TO_PLAY";
                else if(currentOption == 2) gameState = "CHAR_SELECT";
                else if(currentOption == 3) gameState = "CREDITS";
                else if(currentOption == 4) System.exit(0);
            }
        }
        else if(gameState.equals("CHAR_SELECT")) {
            if(k == KeyEvent.VK_RIGHT) { charSelecionado++; if(charSelecionado>2) charSelecionado=0; carregarPersonagem(); }
            if(k == KeyEvent.VK_LEFT) { charSelecionado--; if(charSelecionado<0) charSelecionado=2; carregarPersonagem(); }
            if(k == KeyEvent.VK_ENTER) gameState="MENU";
        }
        else if(gameState.equals("HOW_TO_PLAY") || gameState.equals("CREDITS")) {
            if(k == KeyEvent.VK_ENTER || k == KeyEvent.VK_ESCAPE) gameState = "MENU";
        }
        else if(gameState.equals("GAME_OVER")) {
            if(k == KeyEvent.VK_ENTER) { nivel=1; life=100; isDead=false; iniciarNivel(1); gameState="GAME"; }
        }
        else if(gameState.equals("GAME")) {
            if(k == KeyEvent.VK_D) right = true;
            if(k == KeyEvent.VK_A) left = true;
            if(k == KeyEvent.VK_W) jump = true;
            if(k == KeyEvent.VK_E) attack = true;
        }
    }

    public void keyReleased(KeyEvent e) {
        int k = e.getKeyCode();
        if(gameState.equals("GAME")) {
            if(k == KeyEvent.VK_D) right = false;
            if(k == KeyEvent.VK_A) left = false;
            if(k == KeyEvent.VK_W) jump = false;
            if(k == KeyEvent.VK_E) { attack = false; attackPressed = false; }
        }
    }
    public void keyTyped(KeyEvent e) {}
    public static void main(String[] args) { new Game().start(); }
}