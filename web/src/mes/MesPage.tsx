import { FactoryScreen } from '../factory/FactoryScreen'
import { WorkOrderList } from './WorkOrderList'

export function MesPage() {
  return (
    <div className="flex flex-col gap-6">
      <FactoryScreen />
      <WorkOrderList />
    </div>
  )
}
