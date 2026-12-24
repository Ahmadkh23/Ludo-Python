# The 3D pictures and films of the game

The python, the snakes, the boards, the dice and the letters are our own 3D scene. No outside models or pictures are
used. The game only shows the finished pictures: it needs no 3D graphics and no internet.

| File | What it makes |
|---|---|
| `Land.java` | the small 3D renderer (path tracer) and the models |
| `StartS.java` | the film of the start page |
| `Ideas.java` | the snakes for the board and the python beside it (night) |
| `Scenes.java` | the empty boards, the dice, the setup, question and winner scenes, the python beside the board (day) |
| `make_film.py` | packs the pictures of a film into the file the game plays (`PythonFilm.java`) |

The boards come from the real game model, so compile against the classes of the game (`build/classes` after `build.bat`).
In this folder:

    javac -d out -cp ../../build/classes *.java
    java -cp "out;../../build/classes" StartS 1920 6 night 0 11.5 0.04 dark
    java -cp "out;../../build/classes" StartS 1920 6 day 0 11.5 0.04
    java -cp "out;../../build/classes" Scenes board pictures

`Scenes` also knows `dice`, `setup`, `question`, `winner` and `strip`. A film takes about an hour. Then:

    python make_film.py night ../../src/main/resources/com/eduludo/assets/start/python-dark.film 82
    python make_film.py day ../../src/main/resources/com/eduludo/assets/start/python-light.film 82
    python make_film.py strip ../../src/main/resources/com/eduludo/assets/scene/beside-light.film 86 beside

The folders for the pictures must exist. The letters need the Windows font Segoe UI Black.

In the game the special squares are somewhere else every time. The picture of a board is therefore empty, and
`BoardScene.java` lays the colours and signs over it, so the light and the shadows stay.
