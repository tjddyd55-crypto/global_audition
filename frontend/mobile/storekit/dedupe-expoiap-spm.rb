#!/usr/bin/env ruby
# frozen_string_literal: true

# pod install이 Swift Package 참조를 다시 만들 때 ExpoIap에 남은
# 이전 OpenIAP product dependency를 제거한다. 앱 결제 코드는 건드리지 않는다.

require 'xcodeproj'

OPENIAP_PRODUCT = 'OpenIAP'
EXPO_IAP_TARGET = 'ExpoIap'

def abort_with(message)
  warn(message)
  exit(1)
end

def pods_project_path
  path = File.expand_path('../ios/Pods/Pods.xcodeproj', __dir__)
  abort_with('Pods.xcodeproj was not found. Run pod install first.') unless File.exist?(path)
  path
end

def expo_iap_target(project)
  target = project.targets.find { |item| item.name == EXPO_IAP_TARGET }
  abort_with('ExpoIap target was not found in Pods.xcodeproj.') unless target
  target
end

def valid_package?(project, package)
  project.root_object.package_references.include?(package)
end

def dedupe_product_dependencies(project, target)
  kept_products = {}
  target.package_product_dependencies.dup.each do |dependency|
    product_name = dependency.product_name
    stale = !valid_package?(project, dependency.package)
    duplicate = kept_products[product_name]
    if stale || duplicate
      target.package_product_dependencies.delete(dependency)
      dependency.remove_from_project
      next
    end
    kept_products[product_name] = dependency
  end
  kept_products.keys
end

def dedupe_frameworks_phase(target)
  seen = {}
  target.frameworks_build_phase.files.dup.each do |build_file|
    name = build_file.display_name.to_s
    next unless name.include?(OPENIAP_PRODUCT)
    if seen[name]
      target.frameworks_build_phase.remove_build_file(build_file)
      next
    end
    seen[name] = true
  end
end

project = Xcodeproj::Project.open(pods_project_path)
target = expo_iap_target(project)
kept = dedupe_product_dependencies(project, target)
dedupe_frameworks_phase(target)
project.save

puts("ExpoIap SPM products kept: #{kept.join(', ')}")
puts("OpenIAP product dependencies: #{target.package_product_dependencies.count { |dep| dep.product_name == OPENIAP_PRODUCT }}")
