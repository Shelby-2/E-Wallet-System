@echo off
cd /d "%~dp0\.."
if not exist build\classes mkdir build\classes
javac -d build\classes ^
-cp "build\classes;lib\sqlite-jdbc-3.53.1.0.jar" ^
--module-path "D:\javafx21\javafx-sdk-21.0.11\lib" ^
--add-modules javafx.controls ^
src\EWalletFX.java
if errorlevel 1 pause & exit /b 1
java -cp "build\classes;lib\sqlite-jdbc-3.53.1.0.jar" --module-path "D:\javafx21\javafx-sdk-21.0.11\lib" --add-modules javafx.controls EWalletFX
pause
