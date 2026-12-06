import { SalesOrderForm } from './SalesOrderForm'
import { SalesOrderList } from './SalesOrderList'

export function ErpPage() {
  return (
    <div className="flex flex-col gap-4">
      <SalesOrderForm />
      <SalesOrderList />
    </div>
  )
}
