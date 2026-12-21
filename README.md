# 💣 Fuse Maze - Custom Java 2D Engine

**Fuse Maze** es un juego de laberintos y bombas desarrollado desde cero en **Java puro (AWT/Swing)**. Este proyecto nace como una demostración técnica de arquitectura de software, aplicando principios de Programación Orientada a Objetos (POO), patrones de diseño y gestión de concurrencia sin depender de motores gráficos de terceros.

<p align="center">
  <img src="docs/capturas/fuse-maze-gameplay.gif" alt="Partida de Fuse Maze: el minero coloca bombas, rompe muros y recoge una vida mientras los murciélagos rondan" width="480">
</p>

## 🕹️ Cómo se juega

Eres un minero atrapado en un laberinto de galerías. Coloca bombas para abrirte paso entre los muros de ladrillo, elimina a todos los murciélagos y encuentra la salida antes de que se acabe el tiempo.

* **Objetivo:** la salida está escondida bajo uno de los muros destructibles. Permanece **tapiada mientras quede algún enemigo** y se abre cuando el nivel queda despejado.
* **Bombas:** explotan a los 3 segundos en forma de cruz. El fuego rompe muros de ladrillo, elimina enemigos (+200 puntos) y también daña al jugador.
* **Vidas y tiempo:** empiezas con 3 vidas y cada nivel dura 2 minutos. Si se agota el tiempo o te quedas sin vidas, es *Game Over*.
* **Niveles:** el juego incluye 2 stages; al completar el último se muestra la pantalla de victoria.

### Objetos

Al romper un muro hay un 40 % de probabilidad de que aparezca un objeto:

| Objeto | Efecto |
|---|---|
| ❤️ **Vida** | +1 vida (aparición rara, sin límite) |
| 🔥 **Alcance +1** | El fuego de tus bombas llega una casilla más lejos |
| 💣 **Bomba +1** | Puedes tener una bomba más colocada a la vez |
| 🚪 **Salida** | Tapiada con candado mientras queden enemigos; abierta, con raíles hacia el túnel, cuando puedes pasar |

<p align="center">
  <img src="docs/capturas/03_explosion.png" alt="Explosión en cruz" width="270">
  <img src="docs/capturas/05_objetos_y_puerta.png" alt="Objetos y salida tapiada" width="270">
  <img src="docs/capturas/06_puerta_abierta.png" alt="Salida abierta" width="270">
</p>

## 🏗️ Arquitectura y Patrones de Diseño

Este proyecto no es solo un juego, es un motor 2D construido a medida. Las principales decisiones técnicas incluyen:

* **Custom Game Loop (Multithreading):** Implementación de un bucle de juego manual aislando la lógica matemática (`Update`) de la renderización gráfica (`Render`). El motor corre en un `Thread` independiente para garantizar fluidez sin bloquear el hilo principal de la interfaz de usuario, controlando los ciclos de CPU mediante pausas calculadas (ticks/FPS).
* **Máquina de Estados Finita (FSM):** Gestión del flujo de la aplicación mediante un `Enum` (`MENU_PRINCIPAL`, `JUGANDO`, `TRANSICION_NIVEL`, `GAME_OVER`, `VICTORIA`). Esto permite desacoplar los controles del teclado y el renderizado visual dependiendo del contexto en el que se encuentre la ejecución.
* **Diseño Guiado por Datos (Data-Driven Design):** El motor separa estrictamente el código fuente del diseño de niveles. Los mapas se parsean dinámicamente en tiempo de ejecución leyendo simples archivos de texto plano (`.txt`). Esto permite escalar el juego a infinitos niveles sin necesidad de recompilar el código.
* **Polimorfismo y Herencia:** Uso intensivo de principios SOLID. Las entidades del juego (Muros, Bombas, Enemigos, PowerUps) heredan de clases base abstractas e implementan comportamientos específicos polimórficos, facilitando un código escalable a la hora de añadir nuevas mecánicas o ítems (ej. `PowerUpFuego`, `PowerUpVida`, `PowerUpBomba`).
* **I/O y Gestión de Recursos:** Carga asíncrona de efectos de sonido cortos (SFX) mediante `Clip` e `InputStream`, garantizando que la lectura a disco no penalice el rendimiento del Game Loop.

### 🎨 Motor gráfico y animación

* **Sprites en pixel art propios:** personaje, enemigos, fuego, bomba, objetos y salida se dibujan desde *spritesheets* (`recursos/fuse_maze_*.png`) recortadas en tiempo de ejecución por fila y columna.
* **Movimiento interpolado con búfer de entrada:** la lógica del jugador avanza por casillas, pero su posición visual se desliza píxel a píxel entre ellas con animación de paso en 4 direcciones. Una tecla pulsada durante el desplazamiento se guarda y se ejecuta al llegar a la casilla, para un control fluido.
* **Fuego por piezas:** cada casilla de una explosión elige su sprite (centro, brazo horizontal o vertical, o una de las cuatro puntas) según qué casillas vecinas arden, y parpadea entre 3 fotogramas.
* **Animaciones por reloj:** bomba (chispa y latido), aleteo de los murciélagos (desfasado por casilla para que no vayan sincronizados) y una animación de muerte del jugador antes de reaparecer.
* **Estado visible en el escenario:** la salida cambia de sprite según queden o no enemigos.
* **Degradación controlada:** cada hoja de sprites se carga desde una constante en `VistaJuego`; si la ruta es `null` o el archivo no existe, el elemento se dibuja con un color plano y el juego sigue funcionando.
* **HUD adaptable:** el marcador (vidas, bombas, puntos, stage y tiempo) se reparte según el ancho real del texto medido con `FontMetrics`, dentro de una caja semitransparente que lo hace legible sobre el escenario.

## 🚀 Instalación y Ejecución

Al estar desarrollado en Java puro, no requiere dependencias externas: solo un JDK (probado con JDK 21).

1. Clona el repositorio:
    ```bash
    git clone https://github.com/josinhoka/fuse-maze.git
    ```
   
2. Entra en la carpeta del proyecto:
    ```bash
    cd fuse-maze
    ```

3. Compila todos los paquetes desde el directorio raíz:
    ```bash
    javac core\Main.java modelo\*.java items\*.java vista\*.java
    ```
    En Linux, macOS o Git Bash usa barras normales: `javac core/Main.java modelo/*.java items/*.java vista/*.java`

4. Ejecuta el motor llamando a la clase principal junto con su paquete:
    ```bash
    java core.Main
    ```

## 🎮 Controles

* **Flechas direccionales:** Movimiento del jugador.
* **Espacio:** Colocar bomba.
* **Enter:** Navegar por los menús / Iniciar partida.

## 👨‍💻 Sobre el Autor

Desarrollado por **José Carlos Lorente**.
Backend & Software Developer con experiencia en Java, SQL, Linux y desarrollo de arquitecturas robustas.

🌐 **Portfolio:** [jclorente.dev](https://jclorente.dev)  
💼 **GitHub:** [@josinhoka](https://github.com/josinhoka)

---
*Este proyecto se distribuye bajo la licencia MIT.*