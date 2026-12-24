@echo off
rem Starts EduLudo with a double-click.
rem Uses dist\EduLudo\EduLudo.exe (Java bundled, nothing to install) when it exists,
rem otherwise dist\EduLudo.jar with the installed Java 17+ (built first if it is missing).
cd /d "%~dp0"
if exist dist\EduLudo\EduLudo.exe (
    start "" dist\EduLudo\EduLudo.exe
    exit /b 0
)
if not exist dist\EduLudo.jar call build.bat || (pause & exit /b 1)
start "" javaw -jar dist\EduLudo.jar
