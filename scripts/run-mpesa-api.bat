@echo off

cd /d "%~dp0.."

echo ================================
echo Building MpesaMessageApiServer
echo ================================

if not exist build\classes (
mkdir build\classes
)

javac ^
-d build\classes ^
-cp "lib\sqlite-jdbc-3.53.1.0.jar;lib\jackson-databind-2.11.1.jar;lib\jackson-core-2.11.1.jar;lib\jackson-annotations-2.11.1.jar" ^
src\MpesaMessageApiServer.java

if errorlevel 1 (
echo.
echo BUILD FAILED
pause
exit /b 1
)

echo.
echo ================================
echo Starting API Server
echo ================================

java ^
-cp "build\classes;lib\sqlite-jdbc-3.53.1.0.jar;lib\jackson-databind-2.11.1.jar;lib\jackson-core-2.11.1.jar;lib\jackson-annotations-2.11.1.jar" ^
MpesaMessageApiServer

pause
