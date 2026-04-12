# Create IntelliJ Run Configurations
# This script generates .idea/runConfigurations XML files for IntelliJ IDEA

$scriptPath = Split-Path -Parent $MyInvocation.MyCommand.Path
$ideaDir = Join-Path $scriptPath ".idea"
$runConfigsDir = Join-Path $ideaDir "runConfigurations"

Write-Host "Creating IntelliJ run configurations..." -ForegroundColor Cyan

# Create directories
if (-not (Test-Path $ideaDir)) {
    New-Item -ItemType Directory -Force -Path $ideaDir | Out-Null
    Write-Host "Created .idea directory" -ForegroundColor Green
}

if (-not (Test-Path $runConfigsDir)) {
    New-Item -ItemType Directory -Force -Path $runConfigsDir | Out-Null
    Write-Host "Created runConfigurations directory" -ForegroundColor Green
}

# ML Engine Configuration
$mlEngineConfig = @"
<component name="ProjectRunConfigurationManager">
  <configuration default="false" name="ML Engine (FastAPI)" type="PythonConfigurationType" factoryName="Python">
    <module name="dics_backend" />
    <option name="INTERPRETER_OPTIONS" value="" />
    <option name="PARENT_ENVS" value="true" />
    <envs>
      <env name="PYTHONUNBUFFERED" value="1" />
    </envs>
    <option name="SDK_HOME" value="`$PROJECT_DIR`$/ml-engine/venv/Scripts/python.exe" />
    <option name="WORKING_DIRECTORY" value="`$PROJECT_DIR`$/ml-engine" />
    <option name="IS_MODULE_SDK" value="false" />
    <option name="ADD_CONTENT_ROOTS" value="true" />
    <option name="ADD_SOURCE_ROOTS" value="true" />
    <EXTENSION ID="PythonCoverageRunConfigurationExtension" runner="coverage.py" />
    <option name="SCRIPT_NAME" value="`$PROJECT_DIR`$/ml-engine/api.py" />
    <option name="PARAMETERS" value="" />
    <option name="SHOW_COMMAND_LINE" value="false" />
    <option name="EMULATE_TERMINAL" value="false" />
    <option name="MODULE_MODE" value="false" />
    <option name="REDIRECT_INPUT" value="false" />
    <option name="INPUT_FILE" value="" />
    <method v="2" />
  </configuration>
</component>
"@

$mlEngineConfig | Out-File -FilePath "$runConfigsDir\ML_Engine__FastAPI_.xml" -Encoding UTF8 -NoNewline
Write-Host "✓ Created ML Engine configuration" -ForegroundColor Green

# Java Backend Configuration (Spring Boot)
$javaBackendConfig = @"
<component name="ProjectRunConfigurationManager">
  <configuration default="false" name="Java Backend (Spring Boot)" type="SpringBootApplicationConfigurationType" factoryName="Spring Boot">
    <module name="dics_backend" />
    <option name="SPRING_BOOT_MAIN_CLASS" value="com.dics.dics_backend.DicsBackendApplication" />
    <option name="ALTERNATIVE_JRE_PATH" />
    <method v="2">
      <option name="Make" enabled="true" />
    </method>
  </configuration>
</component>
"@

$javaBackendConfig | Out-File -FilePath "$runConfigsDir\Java_Backend__Spring_Boot_.xml" -Encoding UTF8 -NoNewline
Write-Host "✓ Created Java Backend configuration" -ForegroundColor Green

# Frontend Configuration
$frontendConfig = @"
<component name="ProjectRunConfigurationManager">
  <configuration default="false" name="Frontend (Vite)" type="js.build_tools.npm">
    <package-json value="`$PROJECT_DIR`$/../dics_frontend/package.json" />
    <command value="run" />
    <scripts>
      <script value="dev" />
    </scripts>
    <node-interpreter value="project" />
    <envs />
    <method v="2" />
  </configuration>
</component>
"@

$frontendConfig | Out-File -FilePath "$runConfigsDir\Frontend__Vite_.xml" -Encoding UTF8 -NoNewline
Write-Host "✓ Created Frontend configuration" -ForegroundColor Green

# Edge Agent Configuration
$edgeAgentConfig = @"
<component name="ProjectRunConfigurationManager">
  <configuration default="false" name="Edge Agent" type="PythonConfigurationType" factoryName="Python">
    <module name="dics_backend" />
    <option name="INTERPRETER_OPTIONS" value="" />
    <option name="PARENT_ENVS" value="true" />
    <envs>
      <env name="PYTHONUNBUFFERED" value="1" />
    </envs>
    <option name="SDK_HOME" value="`$PROJECT_DIR`$/ml-engine/venv/Scripts/python.exe" />
    <option name="WORKING_DIRECTORY" value="`$PROJECT_DIR`$/edge" />
    <option name="IS_MODULE_SDK" value="false" />
    <option name="ADD_CONTENT_ROOTS" value="true" />
    <option name="ADD_SOURCE_ROOTS" value="true" />
    <EXTENSION ID="PythonCoverageRunConfigurationExtension" runner="coverage.py" />
    <option name="SCRIPT_NAME" value="`$PROJECT_DIR`$/edge/edge_agent.py" />
    <option name="PARAMETERS" value="" />
    <option name="SHOW_COMMAND_LINE" value="false" />
    <option name="EMULATE_TERMINAL" value="false" />
    <option name="MODULE_MODE" value="false" />
    <option name="REDIRECT_INPUT" value="false" />
    <option name="INPUT_FILE" value="" />
    <method v="2" />
  </configuration>
</component>
"@

$edgeAgentConfig | Out-File -FilePath "$runConfigsDir\Edge_Agent.xml" -Encoding UTF8 -NoNewline
Write-Host "✓ Created Edge Agent configuration" -ForegroundColor Green

# Compound Configuration (Run All Services)
$compoundConfig = @"
<component name="ProjectRunConfigurationManager">
  <configuration default="false" name="Run All Services" type="CompoundRunConfigurationType">
    <toRun name="ML Engine (FastAPI)" type="PythonConfigurationType" />
    <toRun name="Java Backend (Spring Boot)" type="SpringBootApplicationConfigurationType" />
    <toRun name="Frontend (Vite)" type="js.build_tools.npm" />
    <toRun name="Edge Agent" type="PythonConfigurationType" />
    <method v="2" />
  </configuration>
</component>
"@

$compoundConfig | Out-File -FilePath "$runConfigsDir\Run_All_Services.xml" -Encoding UTF8 -NoNewline
Write-Host "✓ Created Compound configuration (Run All Services)" -ForegroundColor Green

Write-Host ""
Write-Host "========================================" -ForegroundColor Cyan
Write-Host "  Configuration Files Created!" -ForegroundColor Green
Write-Host "========================================" -ForegroundColor Cyan
Write-Host ""
Write-Host "Next steps:" -ForegroundColor Yellow
Write-Host "1. Restart IntelliJ IDEA (or reload project)" -ForegroundColor White
Write-Host "2. Go to Run → Edit Configurations..." -ForegroundColor White
Write-Host "3. You should see all configurations listed" -ForegroundColor White
Write-Host "4. Select 'Run All Services' and click Run" -ForegroundColor White
Write-Host ""
Write-Host "Note: Make sure Python, Java, and Node.js are properly configured in IntelliJ" -ForegroundColor Yellow
Write-Host ""

