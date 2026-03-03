@echo off
echo ========================================
echo Compiling Java files...
echo ========================================

cd /d "%~dp0"

echo.
echo Step 1: Clean target directory
if exist target rmdir /s /q target
mkdir target\classes

echo.
echo Step 2: Compile model classes first
javac -d target\classes -cp "target\classes;%USERPROFILE%\.m2\repository\*" ^
  src\main\java\com\example\demo\model\*.java 2> compile_errors.txt

if %ERRORLEVEL% NEQ 0 (
    echo ERROR: Model compilation failed!
    type compile_errors.txt
    pause
    exit /b 1
)

echo.
echo Step 3: Compile repository classes
javac -d target\classes -cp "target\classes;%USERPROFILE%\.m2\repository\*" ^
  src\main\java\com\example\demo\repository\*.java 2>> compile_errors.txt

if %ERRORLEVEL% NEQ 0 (
    echo ERROR: Repository compilation failed!
    type compile_errors.txt
    pause
    exit /b 1
)

echo.
echo Step 4: Compile controller classes
javac -d target\classes -cp "target\classes;%USERPROFILE%\.m2\repository\*" ^
  src\main\java\com\example\demo\controller\admin\*.java 2>> compile_errors.txt

if %ERRORLEVEL% NEQ 0 (
    echo ERROR: Controller compilation failed!
    type compile_errors.txt
    pause
    exit /b 1
)

echo.
echo ========================================
echo SUCCESS: All files compiled!
echo ========================================
pause
