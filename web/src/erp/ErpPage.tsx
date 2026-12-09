import { SalesOrderDialog } from './SalesOrderDialog'
import { SalesOrderList } from './SalesOrderList'

export function ErpPage() {
  return (
    <div className="flex flex-col gap-4">
      <SalesOrderDialog />
      <SalesOrderList />
    </div>
  )
}
