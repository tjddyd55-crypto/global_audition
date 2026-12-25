#!/usr/bin/env ruby
# frozen_string_literal: true

# prebuild된 iOS 프로젝트에 StoreKit 설정과 심사용 스크린샷 UI 테스트 타깃을 붙인다.
# 앱 결제 로직은 바꾸지 않는다.

require 'fileutils'
require 'xcodeproj'

STOREKIT_FILE_NAME = 'GlobalAuditionCredits.storekit'
TEST_TARGET_NAME = 'GlobalAuditionIapScreenshots'
TEST_SOURCE_NAME = 'IapReviewScreenshotsUITests.swift'
DEPLOYMENT_TARGET = '15.1'

def abort_with(message)
  warn(message)
  exit(1)
end

def mobile_root
  File.expand_path('..', __dir__)
end

def ios_root
  File.join(mobile_root, 'ios')
end

def find_xcodeproj
  projects = Dir[File.join(ios_root, '*.xcodeproj')]
  abort_with('iOS xcodeproj was not found. Run expo prebuild first.') if projects.empty?
  projects.first
end

def app_target(project)
  target = project.targets.find { |item| item.product_type == 'com.apple.product-type.application' }
  abort_with('Application target was not found in the generated Xcode project.') unless target
  target
end

def copy_storekit_into_ios
  source = File.join(__dir__, STOREKIT_FILE_NAME)
  abort_with("Missing #{STOREKIT_FILE_NAME}") unless File.exist?(source)
  destination = File.join(ios_root, STOREKIT_FILE_NAME)
  FileUtils.cp(source, destination)
  destination
end

def copy_ui_test_sources
  destination_dir = File.join(ios_root, TEST_TARGET_NAME)
  FileUtils.mkdir_p(destination_dir)
  FileUtils.cp(File.join(__dir__, TEST_SOURCE_NAME), File.join(destination_dir, TEST_SOURCE_NAME))
  FileUtils.cp(File.join(__dir__, STOREKIT_FILE_NAME), File.join(destination_dir, STOREKIT_FILE_NAME))
  destination_dir
end

def attach_storekit_file(project, storekit_path)
  existing = project.files.find { |file| file.path == STOREKIT_FILE_NAME }
  return existing if existing

  project.main_group.new_file(storekit_path)
end

def add_storekit_test_framework(project, test_target)
  frameworks = project.frameworks_group
  ref = frameworks.files.find { |file| file.path&.end_with?('StoreKitTest.framework') }
  ref ||= frameworks.new_file('System/Library/Frameworks/StoreKitTest.framework')
  test_target.frameworks_build_phase.add_file_reference(ref, true)
end

def configure_test_target(test_target, app)
  unless test_target.dependencies.any? { |dependency| dependency.target == app }
    test_target.add_dependency(app)
  end
  test_target.build_configurations.each do |config|
    settings = config.build_settings
    settings['PRODUCT_BUNDLE_IDENTIFIER'] = 'com.globalaudition.app.iap-screenshots'
    settings['PRODUCT_NAME'] = '$(TARGET_NAME)'
    settings['GENERATE_INFOPLIST_FILE'] = 'YES'
    settings['SWIFT_VERSION'] = '5.0'
    settings['IPHONEOS_DEPLOYMENT_TARGET'] = DEPLOYMENT_TARGET
    settings['TARGETED_DEVICE_FAMILY'] = '1'
    settings['CODE_SIGNING_ALLOWED'] = 'YES'
    settings['CODE_SIGNING_REQUIRED'] = 'NO'
    settings['CODE_SIGN_IDENTITY'] = '-'
    settings['CODE_SIGN_STYLE'] = 'Manual'
    settings['DEVELOPMENT_TEAM'] = ''
    settings['TEST_TARGET_NAME'] = app.name
    settings['LD_RUNPATH_SEARCH_PATHS'] = '$(inherited) @executable_path/Frameworks @loader_path/Frameworks'
    settings['SDKROOT'] = 'iphoneos'
    settings['SUPPORTED_PLATFORMS'] = 'iphoneos iphonesimulator'
  end
end

def add_ui_test_target(project, app, test_dir)
  existing = project.targets.find { |item| item.name == TEST_TARGET_NAME }
  if existing
    configure_test_target(existing, app)
    return existing
  end

  test_target = project.new_target(:ui_test_bundle, TEST_TARGET_NAME, :ios, DEPLOYMENT_TARGET)
  group = project.main_group.find_subpath(TEST_TARGET_NAME, true)
  group.set_source_tree('<group>')
  group.set_path(TEST_TARGET_NAME)

  swift_ref = group.new_reference(File.join(test_dir, TEST_SOURCE_NAME))
  swift_ref.last_known_file_type = 'sourcecode.swift'
  test_target.add_file_references([swift_ref])

  storekit_ref = group.new_reference(File.join(test_dir, STOREKIT_FILE_NAME))
  storekit_ref.last_known_file_type = 'text.json'
  test_target.resources_build_phase.add_file_reference(storekit_ref, true)

  configure_test_target(test_target, app)
  add_storekit_test_framework(project, test_target)
  project.root_object.attributes['TargetAttributes'] ||= {}
  project.root_object.attributes['TargetAttributes'][test_target.uuid] = {
    'TestTargetID' => app.uuid
  }
  test_target
end

def shared_scheme_path(project_path, scheme_name)
  File.join(project_path, 'xcshareddata', 'xcschemes', "#{scheme_name}.xcscheme")
end

def ensure_shared_scheme(project_path, scheme_name)
  destination = shared_scheme_path(project_path, scheme_name)
  return destination if File.exist?(destination)

  user_schemes = Dir[File.join(project_path, 'xcuserdata', '*', 'xcschemes', "#{scheme_name}.xcscheme")]
  abort_with("Shared scheme #{scheme_name} was not found.") if user_schemes.empty?

  FileUtils.mkdir_p(File.dirname(destination))
  FileUtils.cp(user_schemes.first, destination)
  destination
end

def add_storekit_reference(xml, action_tag)
  xml.sub(/<#{action_tag}\b[\s\S]*?<\/#{action_tag}>/) do |action_xml|
    next action_xml if action_xml.include?('StoreKitConfigurationFileReference')

    action_xml.sub(
      /<#{action_tag}\b[^>]*>/,
      "\\0\n      <StoreKitConfigurationFileReference\n         identifier = \"#{STOREKIT_FILE_NAME}\">\n      </StoreKitConfigurationFileReference>"
    )
  end
end

def add_archive_repair_phase(app)
  phase_name = 'Repair ExpoIap OpenIAP archive'
  return if app.shell_script_build_phases.any? { |phase| phase.name == phase_name }

  phase = app.new_shell_script_build_phase(phase_name)
  phase.shell_script = <<~SCRIPT
    bash "${SRCROOT}/../storekit/repair-expoiap-archive.sh" \\
      "${BUILT_PRODUCTS_DIR}/ExpoIap/libExpoIap.a"
  SCRIPT
  app.build_phases.delete(phase)
  frameworks_index = app.build_phases.index(app.frameworks_build_phase) || app.build_phases.length
  app.build_phases.insert(frameworks_index, phase)
end

def wire_scheme(project, project_path, app, test_target)
  scheme_path = ensure_shared_scheme(project_path, app.name)
  scheme = Xcodeproj::XCScheme.new(scheme_path)
  scheme.test_action.build_configuration = 'Release'
  scheme.launch_action.build_configuration = 'Release'
  already_added = scheme.test_action.testables.any? do |testable|
    testable.buildable_references.any? { |ref| ref.target_name == TEST_TARGET_NAME }
  end
  unless already_added
    scheme.test_action.add_testable(Xcodeproj::XCScheme::TestAction::TestableReference.new(test_target))
    scheme.build_action.add_entry(Xcodeproj::XCScheme::BuildAction::Entry.new(test_target).tap do |entry|
      entry.build_for_running = false
      entry.build_for_profiling = false
      entry.build_for_archiving = false
      entry.build_for_analyzing = false
      entry.build_for_testing = true
    end)
  end
  scheme.save!

  xml = File.read(scheme_path)
  xml = add_storekit_reference(xml, 'LaunchAction')
  xml = add_storekit_reference(xml, 'TestAction')
  File.write(scheme_path, xml)
  scheme_path
end

project_path = find_xcodeproj
project = Xcodeproj::Project.open(project_path)
app = app_target(project)
storekit_path = copy_storekit_into_ios
test_dir = copy_ui_test_sources
attach_storekit_file(project, storekit_path)
test_target = add_ui_test_target(project, app, test_dir)
add_archive_repair_phase(app)
project.save
scheme_path = wire_scheme(project, project_path, app, test_target)

puts("Attached #{STOREKIT_FILE_NAME} to #{scheme_path}")
puts("UI test target: #{TEST_TARGET_NAME}")
